package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.ShippingZoneMember;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantAddonFee;
import com.leadsgen.accounting.pricing.domain.VariantPriceSheet;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import com.leadsgen.accounting.pricing.domain.VariantSideFee;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.pricing.dto.ImportSummaryResponse;
import com.leadsgen.accounting.pricing.exception.PriceImportException;
import com.leadsgen.accounting.pricing.parse.AddonValue;
import com.leadsgen.accounting.pricing.parse.ParsedPriceRow;
import com.leadsgen.accounting.pricing.parse.ParsedPriceSheet;
import com.leadsgen.accounting.pricing.parse.PriceSheetParser;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import com.leadsgen.accounting.pricing.parse.ZoneDef;
import com.leadsgen.accounting.product.domain.ProductVariant;
import jakarta.persistence.EntityManager;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Parse file giá bán ngoài transaction, resolve location, rồi ghi giá theo từng variant. Ghi theo
 * LÔ (mỗi {@link #CHUNK_SIZE} dòng = 1 transaction) để không giữ connection quá lâu (§1.11/§1.21):
 * lô lỗi chỉ rollback lô đó, các lô trước đã commit; re-import idempotent nên chạy lại là bù đủ.
 * Upsert theo unique key → re-import = cập nhật. Tiền 2 chữ số thập phân, rate 4 chữ số, HALF_UP.
 */
@Service
@RequiredArgsConstructor
public class PriceImportServiceImpl implements PriceImportService {

  private static final Logger log = LoggerFactory.getLogger(PriceImportServiceImpl.class);
  private static final int CHUNK_SIZE = 20;

  private final PriceSheetParser parser;
  private final VariantResolver variantResolver;
  private final LocationRepository locationRepository;
  private final VariantPriceSheetRepository sheetRepository;
  private final VariantTierPriceRepository tierRepository;
  private final VariantSideFeeRepository sideFeeRepository;
  private final VariantAddonFeeRepository addonRepository;
  private final VariantShippingPriceRepository shippingRepository;
  private final ShippingZoneMemberRepository zoneMemberRepository;
  private final EntityManager entityManager;
  private final PlatformTransactionManager transactionManager;

  @Override
  public ImportSummaryResponse importPriceSheet(InputStream input, String sourceFile) {
    ParsedPriceSheet sheet;
    try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
      sheet = parser.parseSheet(reader);
    } catch (java.io.IOException e) {
      throw new PriceImportException("Không đọc được file giá bán.", e);
    }
    List<ParsedPriceRow> rows = sheet.rows();
    if (rows.isEmpty()) {
      throw new PriceImportException("File không có dòng giá hợp lệ.");
    }
    String tag = resolveTag(rows);
    List<Location> tagLocations = findTagLocations(tag);
    List<String> locationIds = tagLocations.stream().map(Location::getId).toList();
    String primaryLocation = pickPrimaryLocation(tagLocations, sourceFile);
    // Index màu liệt kê tường minh (1 lần/ file) → dòng "The rest color" phủ các màu còn lại.
    Map<String, Set<String>> explicitColors = VariantResolver.buildExplicitColorIndex(rows);

    // Zone membership theo file (parse từ header) → ghi đè 1 bộ theo tag trước khi gán giá.
    TransactionTemplate zoneTx = new TransactionTemplate(transactionManager);
    zoneTx.executeWithoutResult(status -> persistZoneMembers(tag, sheet.zones()));
    log.info(
        "Bắt đầu import {} dòng giá cho tag (location {}, primary {}, file {})",
        rows.size(),
        locationIds,
        primaryLocation,
        sourceFile);

    ImportStats stats = new ImportStats();
    long startedAt = System.currentTimeMillis();
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
      List<ParsedPriceRow> chunk = rows.subList(from, Math.min(from + CHUNK_SIZE, rows.size()));
      tx.executeWithoutResult(
          status ->
              processChunk(
                  chunk, locationIds, primaryLocation, explicitColors, sourceFile, stats));
      log.info(
          "...đã xử lý {}/{} dòng, gán giá {} variant, tạo mới {} variant ({} ms)",
          stats.rowsTotal(),
          rows.size(),
          stats.variantsPriced(),
          stats.variantsCreated(),
          System.currentTimeMillis() - startedAt);
    }
    log.info(
        "Hoàn tất import: {} dòng, {} variant gán giá, {} variant + {} product tạo mới, {} dòng bỏ"
            + " qua ({} ms)",
        stats.rowsTotal(),
        stats.variantsPriced(),
        stats.variantsCreated(),
        stats.productsCreated(),
        stats.rowsSkipped(),
        System.currentTimeMillis() - startedAt);
    return toResponse(primaryLocation, sourceFile, stats);
  }

  /**
   * Xử lý 1 lô trong 1 transaction; flush+clear mỗi dòng để giữ persistence context nhỏ (O(n) thay
   * vì O(n²)).
   */
  private void processChunk(
      List<ParsedPriceRow> chunk,
      List<String> locationIds,
      String primaryLocation,
      Map<String, Set<String>> explicitColors,
      String sourceFile,
      ImportStats stats) {
    for (ParsedPriceRow row : chunk) {
      stats.incRows();
      processRow(row, locationIds, primaryLocation, explicitColors, sourceFile, stats);
      entityManager.flush();
      entityManager.clear();
    }
  }

  private void processRow(
      ParsedPriceRow row,
      List<String> locationIds,
      String primaryLocation,
      Map<String, Set<String>> explicitColors,
      String sourceFile,
      ImportStats stats) {
    List<ProductVariant> variants =
        variantResolver.resolve(row, locationIds, primaryLocation, explicitColors, stats);
    for (ProductVariant variant : variants) {
      // fresh = chưa có price sheet cho variant → bỏ luôn các findBy con (lần import đầu insert
      // thẳng).
      boolean fresh = upsertSheet(variant, row, sourceFile);
      upsertTiers(variant.getId(), row.tierPrices(), fresh);
      upsertSideFees(variant.getId(), row.sideFees(), fresh);
      upsertAddons(variant.getId(), row.addons(), fresh);
      upsertShipping(variant.getId(), row.shippingPrices(), fresh);
    }
    stats.addPriced(variants.size());
  }

  // ----- Location -----

  /**
   * Lấy TẤT CẢ location của tag (cột Location trong file). 1 file giá phủ cả location chính lẫn
   * location Label cùng tag (vd Matterhorn = {TSC, TSC TTS}) — hàng UL khớp variant ở location
   * Label, hàng thường ở location chính. Match variant theo cả tập này để không bỏ sót.
   */
  /** Tag của file = cột Location (vd "Matterhorn"). */
  private String resolveTag(List<ParsedPriceRow> rows) {
    return rows.stream()
        .map(ParsedPriceRow::locationLabel)
        .filter(s -> s != null && !s.isBlank())
        .findFirst()
        .orElseThrow(() -> new PriceImportException("Thiếu cột Location trong file."));
  }

  private List<Location> findTagLocations(String tag) {
    List<Location> candidates = locationRepository.findByTag(tag);
    if (candidates.isEmpty()) {
      throw new PriceImportException("Không có location nào có tag '" + tag + "'.");
    }
    return candidates;
  }

  /**
   * Location mặc định để tạo orphan (variant màu cụ thể chưa có ở location nào của tag). Ưu tiên
   * location khớp tên file ("...- TSC" → TSC); không khớp được thì lấy location đầu.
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
        "Không phân biệt được location chính từ tên file '{}' trong [{}]; dùng {} làm primary.",
        sourceFile,
        describe(candidates),
        candidates.get(0).getId());
    return candidates.get(0).getId();
  }

  /** Chọn location có tên (chuẩn hoá) là chuỗi con của tên file. Nhiều/không có → null. */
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

  private static String describe(List<Location> locations) {
    return locations.stream()
        .map(l -> l.getId() + ":" + l.getName())
        .collect(Collectors.joining(", "));
  }

  // ----- Upserts -----

  /**
   * @return true nếu sheet chưa tồn tại (variant mới được gán giá lần đầu).
   */
  private boolean upsertSheet(ProductVariant variant, ParsedPriceRow row, String sourceFile) {
    VariantPriceSheet sheet = sheetRepository.findByVariantId(variant.getId()).orElse(null);
    boolean fresh = sheet == null;
    if (fresh) {
      sheet = VariantPriceSheet.builder().variantId(variant.getId()).build();
    }
    sheet.setLocationId(variant.getLocationId());
    sheet.setProductShortcode(variant.getProductShortcode());
    sheet.setPoint(scale4(row.point()));
    sheet.setMarkupRate(scale4(row.markupRate()));
    // Tax / Shipping Group: parser bỏ qua (không quan tâm) → luôn null; clear trên cả re-import.
    sheet.setTax(row.tax());
    sheet.setShippingGroup(row.shippingGroup());
    sheet.setSourceFile(sourceFile);
    sheetRepository.save(sheet);
    return fresh;
  }

  private void upsertTiers(String variantId, Map<TierCode, BigDecimal> tiers, boolean fresh) {
    tiers.forEach(
        (code, price) -> {
          if (price == null) {
            return;
          }
          VariantTierPrice entity =
              fresh
                  ? VariantTierPrice.builder().variantId(variantId).tierCode(code).build()
                  : tierRepository
                      .findByVariantIdAndTierCode(variantId, code)
                      .orElseGet(
                          () ->
                              VariantTierPrice.builder()
                                  .variantId(variantId)
                                  .tierCode(code)
                                  .build());
          entity.setPrice(scale2(price));
          tierRepository.save(entity);
        });
  }

  private void upsertSideFees(String variantId, Map<String, BigDecimal> sideFees, boolean fresh) {
    sideFees.forEach(
        (type, amount) -> {
          if (amount == null) {
            return;
          }
          VariantSideFee entity =
              fresh
                  ? VariantSideFee.builder().variantId(variantId).feeType(type).build()
                  : sideFeeRepository
                      .findByVariantIdAndFeeType(variantId, type)
                      .orElseGet(
                          () ->
                              VariantSideFee.builder().variantId(variantId).feeType(type).build());
          entity.setAmount(scale2(amount));
          sideFeeRepository.save(entity);
        });
  }

  private void upsertAddons(String variantId, List<AddonValue> addons, boolean fresh) {
    for (AddonValue addon : addons) {
      AddonType type = addon.type();
      VariantAddonFee entity =
          fresh
              ? VariantAddonFee.builder().variantId(variantId).addonType(type).build()
              : addonRepository
                  .findByVariantIdAndAddonType(variantId, type)
                  .orElseGet(
                      () -> VariantAddonFee.builder().variantId(variantId).addonType(type).build());
      entity.setFirstAmount(scale2(addon.firstAmount()));
      entity.setAddingAmount(scale2(addon.addingAmount()));
      addonRepository.save(entity);
    }
  }

  /**
   * Ghi đè membership zone của file theo TAG (1 bộ dùng chung cho mọi location cùng tag). Xoá sạch
   * rồi insert lại để re-import idempotent. Chỉ US_STATE &amp; nhóm COUNTRY có member; US/WW fallback
   * ở resolver nên bỏ qua.
   */
  private void persistZoneMembers(String tag, List<ZoneDef> zones) {
    zoneMemberRepository.deleteByTag(tag);
    for (ZoneDef zone : zones) {
      for (String code : zone.members()) {
        zoneMemberRepository.save(
            ShippingZoneMember.builder()
                .tag(tag)
                .memberCode(code)
                .zoneKey(zone.zoneKey())
                .kind(zone.kind())
                .build());
      }
    }
  }

  private void upsertShipping(String variantId, List<ShippingValue> shippingPrices, boolean fresh) {
    for (ShippingValue ship : shippingPrices) {
      VariantShippingPrice entity =
          fresh
              ? VariantShippingPrice.builder()
                  .variantId(variantId)
                  .method(ship.method())
                  .zone(ship.zone())
                  .build()
              : shippingRepository
                  .findByVariantIdAndMethodAndZone(variantId, ship.method(), ship.zone())
                  .orElseGet(
                      () ->
                          VariantShippingPrice.builder()
                              .variantId(variantId)
                              .method(ship.method())
                              .zone(ship.zone())
                              .build());
      entity.setFirstAmount(scale2(ship.firstAmount()));
      entity.setAddingAmount(scale2(ship.addingAmount()));
      shippingRepository.save(entity);
    }
  }

  // ----- Helpers -----

  private static BigDecimal scale2(BigDecimal v) {
    return v == null ? null : v.setScale(2, RoundingMode.HALF_UP);
  }

  private static BigDecimal scale4(BigDecimal v) {
    return v == null ? null : v.setScale(4, RoundingMode.HALF_UP);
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
