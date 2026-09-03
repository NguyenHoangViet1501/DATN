package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.ImportStats;
import com.leadsgen.accounting.pricing.ImportWindow;
import com.leadsgen.accounting.pricing.ShippingZoneMemberRepository;
import com.leadsgen.accounting.pricing.VariantResolver;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingZoneMember;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import com.leadsgen.accounting.pricing.exception.PriceImportException;
import com.leadsgen.accounting.pricing.parse.ParsedPriceRow;
import com.leadsgen.accounting.pricing.parse.ZoneDef;
import com.leadsgen.accounting.pricing.supplier.parse.ParsedSupplierRow;
import com.leadsgen.accounting.pricing.supplier.parse.ParsedSupplierSheet;
import com.leadsgen.accounting.pricing.supplier.parse.SupplierPriceSheetParser;
import com.leadsgen.accounting.product.domain.ProductVariant;
import jakarta.persistence.EntityManager;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Parse file bảng giá trả sup NGOÀI transaction, resolve location theo tag, rồi ghi giá theo từng
 * variant. Ghi theo LÔ ({@link #CHUNK_SIZE} dòng = 1 transaction) để không giữ connection quá lâu
 * (§1.11/§1.21): lô lỗi chỉ rollback lô đó; re-import idempotent nên chạy lại là bù đủ.
 *
 * <p>Dùng lại {@link VariantResolver} của bảng giá bán (fan-out "All color" × size × location-tag,
 * tạo variant còn thiếu) — file trả sup định danh sản phẩm bằng đúng bộ (shortcode, size, color,
 * location) như file giá bán.
 */
@Service
@RequiredArgsConstructor
public class SupplierPriceImportServiceImpl implements SupplierPriceImportService {

  private static final Logger log = LoggerFactory.getLogger(SupplierPriceImportServiceImpl.class);
  private static final int CHUNK_SIZE = 20;

  private final SupplierPriceSheetParser parser;
  private final VariantResolver variantResolver;
  private final LocationRepository locationRepository;
  private final SupplierPriceWriter writer;
  private final ShippingZoneMemberRepository zoneMemberRepository;
  private final EntityManager entityManager;
  private final PlatformTransactionManager transactionManager;

  @Override
  public ImportSummaryResponse importSupplierSheet(
      InputStream input, String sourceFile, UUID jobId, ImportWindow window) {
    ParsedSupplierSheet sheet;
    try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
      sheet = parser.parseSheet(reader);
    } catch (IOException e) {
      throw new PriceImportException("Không đọc được file bảng giá trả sup.", e);
    }
    if (sheet.rows().isEmpty()) {
      throw new PriceImportException("File không có dòng giá hợp lệ.");
    }
    ImportStats stats = new ImportStats();
    SupplierWriteContext ctx = SupplierWriteContext.of(jobId, sourceFile, window);
    long startedAt = System.currentTimeMillis();
    String lastPrimary = null;

    // Gom dòng theo TAG (cột Location): 1 file có thể gộp nhiều xưởng → mỗi tag resolve location
    // riêng, nếu không giá xưởng này áp nhầm sang xưởng kia.
    for (Map.Entry<String, List<ParsedSupplierRow>> entry : groupByTag(sheet.rows()).entrySet()) {
      String primary = importTag(entry.getKey(), entry.getValue(), sheet.zones(), ctx, stats);
      if (primary != null) {
        lastPrimary = primary;
      }
    }

    log.info(
        "Hoàn tất import giá trả sup {}: {} dòng, {} variant gán giá, {} variant + {} product mới,"
            + " {} bỏ qua ({} ms)",
        sourceFile,
        stats.rowsTotal(),
        stats.variantsPriced(),
        stats.variantsCreated(),
        stats.productsCreated(),
        stats.rowsSkipped(),
        System.currentTimeMillis() - startedAt);
    return toResponse(lastPrimary, sourceFile, stats);
  }

  private static Map<String, List<ParsedSupplierRow>> groupByTag(List<ParsedSupplierRow> rows) {
    Map<String, List<ParsedSupplierRow>> byTag = new LinkedHashMap<>();
    for (ParsedSupplierRow row : rows) {
      String label = row.locationLabel() == null ? "" : row.locationLabel().trim();
      byTag.computeIfAbsent(label, k -> new ArrayList<>()).add(row);
    }
    return byTag;
  }

  /**
   * Ghi toàn bộ dòng của 1 tag. Trả location "chính" của tag (để hiển thị ở job); null nếu tag
   * không resolve được location → toàn bộ dòng của tag bị bỏ qua có lý do.
   */
  private String importTag(
      String tag,
      List<ParsedSupplierRow> rows,
      List<ZoneDef> zones,
      SupplierWriteContext ctx,
      ImportStats stats) {
    List<Location> locations = tag.isBlank() ? List.of() : locationRepository.findByTag(tag);
    if (locations.isEmpty()) {
      log.warn("Bỏ qua {} dòng: tag '{}' không có location trong DB.", rows.size(), tag);
      rows.forEach(
          r -> {
            stats.incRows();
            stats.skip(
                r.shortcode(),
                joinSizes(r),
                r.color(),
                r.rowNumber(),
                "tag '" + tag + "' không có location");
          });
      return null;
    }
    List<String> locationIds = locations.stream().map(Location::getId).toList();
    String primary = pickPrimaryLocation(locations, ctx.sourceFile());
    List<ParsedPriceRow> variantRows = rows.stream().map(ParsedSupplierRow::toVariantRow).toList();
    Map<String, Set<String>> explicitColors = VariantResolver.buildExplicitColorIndex(variantRows);

    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    tx.executeWithoutResult(status -> persistZoneMembers(tag, zones));
    for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
      List<ParsedSupplierRow> chunk = rows.subList(from, Math.min(from + CHUNK_SIZE, rows.size()));
      tx.executeWithoutResult(
          status -> processChunk(chunk, locationIds, primary, explicitColors, ctx, stats));
    }
    log.info(
        "Tag {} ({} location): {} dòng giá trả sup — priced {}, variant mới {}.",
        tag,
        locationIds.size(),
        rows.size(),
        stats.variantsPriced(),
        stats.variantsCreated());
    return primary;
  }

  /** 1 lô = 1 transaction; flush+clear mỗi dòng để persistence context không phình theo file. */
  private void processChunk(
      List<ParsedSupplierRow> chunk,
      List<String> locationIds,
      String primaryLocation,
      Map<String, Set<String>> explicitColors,
      SupplierWriteContext ctx,
      ImportStats stats) {
    for (ParsedSupplierRow row : chunk) {
      stats.incRows();
      processRow(row, locationIds, primaryLocation, explicitColors, ctx, stats);
      entityManager.flush();
      entityManager.clear();
    }
  }

  private void processRow(
      ParsedSupplierRow row,
      List<String> locationIds,
      String primaryLocation,
      Map<String, Set<String>> explicitColors,
      SupplierWriteContext ctx,
      ImportStats stats) {
    List<ProductVariant> variants =
        variantResolver.resolve(
            row.toVariantRow(), locationIds, primaryLocation, explicitColors, stats);
    for (ProductVariant variant : variants) {
      // Tắt bản giá cũ CÙNG WINDOW của variant — chỉ 1 lần/variant/lần import (variant có thể bị
      // chạm bởi nhiều dòng: dòng "All color" + dòng màu cụ thể).
      if (stats.markForDeactivation(variant.getId())) {
        writer.deactivateWindow(variant.getId(), ctx.applyFrom());
      }
      boolean fresh = writer.upsertSheet(variant, row, ctx);
      writer.upsertPrintFees(variant.getId(), row.printFees(), ctx, fresh);
      writer.upsertAddons(variant.getId(), row.addons(), ctx, fresh);
      writer.upsertShipping(variant.getId(), row.shippingPrices(), ctx, fresh);
    }
    stats.addPriced(variants.size());
  }

  /**
   * Ghi đè membership zone của file theo TAG với nguồn {@link PriceSource#SUPPLIER} — không đụng
   * zone của giá bán (FACTORY/PROMOTION). Xoá sạch rồi insert lại để re-import idempotent.
   *
   * <p>Một mã CHỈ được thuộc 1 zone (unique {@code tag, member_code, price_source}) nhưng file có
   * thể khai nó ở nhiều cột — vd Rocky có cả cột nhóm "GB,FR,DE" (bản cũ) lẫn cột riêng "GB", "FR",
   * "DE" (bản mới hơn bên phải). Chốt theo cột PHẢI NHẤT, đúng quy ước "khối bên phải là bản mới"
   * của file; zone cũ mất thành viên nên không còn được resolve tới — đúng ý nghĩa "đã bị thay".
   * Không lọc thì insert trùng khoá → cả lần import lỗi.
   *
   * <p>File KHÔNG khai zone nhóm nào (chỉ có cột US/WW — hai zone này resolver tự fallback, không
   * cần membership) thì KHÔNG xoá gì. Nhiều xưởng có thể dùng CHUNG một tag (tag {@code China} =
   * Champy, EffiPrint, Xufa, Tayna, TianLong) mà zone lại lưu theo tag: xoá vô điều kiện thì import
   * xưởng chỉ-có-US/WW sẽ gỡ sạch nhóm nước của xưởng khác cùng tag, và đơn của xưởng đó âm thầm
   * tụt về giá WW. Đã xảy ra thật: import Xufa xoá 46 mã của Champy.
   */
  private void persistZoneMembers(String tag, List<ZoneDef> zones) {
    if (zones.isEmpty()) {
      return;
    }
    zoneMemberRepository.deleteByTagAndPriceSource(tag, PriceSource.SUPPLIER);
    Map<String, ZoneDef> ownerByCode = new LinkedHashMap<>();
    for (ZoneDef zone : zones) {
      zone.members().forEach(code -> ownerByCode.put(code, zone));
    }
    ownerByCode.forEach(
        (code, zone) ->
            zoneMemberRepository.save(
                ShippingZoneMember.builder()
                    .tag(tag)
                    .memberCode(code)
                    .zoneKey(zone.zoneKey())
                    .kind(zone.kind())
                    .priceSource(PriceSource.SUPPLIER)
                    .build()));
  }

  /**
   * Location mặc định của tag: ưu tiên location có tên khớp tên file ("… - TSC" → TSC), không khớp
   * được thì lấy location đầu (và log cảnh báo).
   */
  private String pickPrimaryLocation(List<Location> candidates, String sourceFile) {
    if (candidates.size() == 1) {
      return candidates.get(0).getId();
    }
    Location matched = disambiguateByFileName(candidates, sourceFile);
    if (matched != null) {
      return matched.getId();
    }
    log.warn(
        "Không phân biệt được location chính từ tên file '{}'; dùng {} làm primary.",
        sourceFile,
        candidates.get(0).getId());
    return candidates.get(0).getId();
  }

  private static Location disambiguateByFileName(List<Location> candidates, String sourceFile) {
    String normFile = normalizeAlnum(sourceFile);
    Location found = null;
    for (Location candidate : candidates) {
      String name = normalizeAlnum(candidate.getName());
      if (!name.isEmpty() && normFile.contains(name)) {
        if (found != null) {
          return null; // nhiều tên cùng khớp → không chắc chắn
        }
        found = candidate;
      }
    }
    return found;
  }

  private static String normalizeAlnum(String s) {
    return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
  }

  private static String joinSizes(ParsedSupplierRow row) {
    return row.sizeNames() == null || row.sizeNames().isEmpty()
        ? null
        : String.join(",", row.sizeNames());
  }

  private static ImportSummaryResponse toResponse(
      String locationId, String sourceFile, ImportStats stats) {
    return new ImportSummaryResponse(
        locationId,
        sourceFile,
        stats.rowsTotal(),
        stats.variantsPriced(),
        stats.variantsCreated(),
        stats.productsCreated(),
        stats.rowsSkipped(),
        stats.details());
  }
}
