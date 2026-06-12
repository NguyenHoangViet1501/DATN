package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.PriceSource;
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
import com.leadsgen.accounting.pricing.parse.PriceSheetParserRouter;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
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

  private final PriceSheetParserRouter parser;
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
  public ImportSummaryResponse importPriceSheet(
      InputStream input, String sourceFile, PriceSource source) {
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
    ImportStats stats = new ImportStats();

    // FULL-REPLACE giá KHUYẾN MÃI: file KM là TOÀN BỘ KM hiện hành → xoá sạch PROMOTION cũ trước khi
    // ghi, để SP đã rút khỏi KM tự biến mất. Giá xưởng (FACTORY) KHÔNG đụng tới.
    if (source == PriceSource.PROMOTION) {
      new TransactionTemplate(transactionManager).executeWithoutResult(s -> clearPromotionPrices());
      log.info("Full-replace KM: đã xoá toàn bộ giá PROMOTION cũ trước khi import file {}", sourceFile);
    }

    // Gom dòng theo TAG (cột Location). File có thể GỘP NHIỀU XƯỞNG (vd CTKM: cùng SKU ở Matterhorn
    // 7.5 và Sierra 6.35) → mỗi tag phải resolve location RIÊNG, nếu không giá xưởng này áp nhầm
    // sang xưởng kia. File 1-xưởng vẫn đúng (chỉ 1 tag).
    Map<String, List<ParsedPriceRow>> byTag = new LinkedHashMap<>();
    for (ParsedPriceRow row : rows) {
      String label = row.locationLabel() == null ? "" : row.locationLabel().trim();
      byTag.computeIfAbsent(label, k -> new ArrayList<>()).add(row);
    }

    long startedAt = System.currentTimeMillis();
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    TransactionTemplate zoneTx = new TransactionTemplate(transactionManager);
    String lastPrimary = null;

    for (Map.Entry<String, List<ParsedPriceRow>> entry : byTag.entrySet()) {
      String tag = entry.getKey();
      List<ParsedPriceRow> tagRows = entry.getValue();
      List<Location> tagLocations = tag.isBlank() ? List.of() : locationRepository.findByTag(tag);
      if (tagLocations.isEmpty()) {
        log.warn(
            "Bỏ qua {} dòng: tag '{}' không có location trong DB (file {}).",
            tagRows.size(),
            tag,
            sourceFile);
        tagRows.forEach(
            r -> {
              stats.incRows();
              stats.skip(
                  r.shortcode(),
                  joinSizes(r),
                  r.color(),
                  r.rowNumber(),
                  "tag '" + tag + "' không có location");
            });
        continue;
      }
      List<String> locationIds = tagLocations.stream().map(Location::getId).toList();
      String primaryLocation = pickPrimaryLocation(tagLocations, sourceFile);
      lastPrimary = primaryLocation;
      Map<String, Set<String>> explicitColors = VariantResolver.buildExplicitColorIndex(tagRows);
      zoneTx.executeWithoutResult(status -> persistZoneMembers(tag, sheet.zones(), source));

      for (int from = 0; from < tagRows.size(); from += CHUNK_SIZE) {
        List<ParsedPriceRow> chunk =
            tagRows.subList(from, Math.min(from + CHUNK_SIZE, tagRows.size()));
        tx.executeWithoutResult(
            status ->
                processChunk(
                    chunk, locationIds, primaryLocation, explicitColors, sourceFile, source,
                    stats));
      }
      log.info(
          "Tag {} ({} location): {} dòng — priced {}, variant mới {}.",
          tag,
          locationIds.size(),
          tagRows.size(),
          stats.variantsPriced(),
          stats.variantsCreated());
    }

    log.info(
        "Hoàn tất import {}: {} dòng, {} variant gán giá, {} variant + {} product mới, {} bỏ qua"
            + " ({} ms)",
        sourceFile,
        stats.rowsTotal(),
        stats.variantsPriced(),
        stats.variantsCreated(),
        stats.productsCreated(),
        stats.rowsSkipped(),
        System.currentTimeMillis() - startedAt);
    return toResponse(lastPrimary, sourceFile, stats);
  }

  private static String joinSizes(ParsedPriceRow row) {
    return row.sizeNames() == null || row.sizeNames().isEmpty()
        ? null
        : String.join(",", row.sizeNames());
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
      PriceSource source,
      ImportStats stats) {
    for (ParsedPriceRow row : chunk) {
      stats.incRows();
      processRow(row, locationIds, primaryLocation, explicitColors, sourceFile, source, stats);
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
      PriceSource source,
      ImportStats stats) {
    List<ProductVariant> variants =
        variantResolver.resolve(row, locationIds, primaryLocation, explicitColors, stats);
    for (ProductVariant variant : variants) {
      // fresh = chưa có price sheet cho variant Ở NGUỒN NÀY → bỏ luôn các findBy con (insert thẳng).
      boolean fresh = upsertSheet(variant, row, sourceFile, source);
      upsertTiers(variant.getId(), row.tierPrices(), source, fresh);
      upsertSideFees(variant.getId(), row.sideFees(), source, fresh);
      upsertAddons(variant.getId(), row.addons(), source, fresh);
      upsertShipping(variant.getId(), row.shippingPrices(), source, fresh);
    }
    stats.addPriced(variants.size());
  }

  // ----- Location -----

  /**
   * Lấy TẤT CẢ location của tag (cột Location trong file). 1 tag có thể gồm location chính lẫn
   * location Label (vd Matterhorn = {TSC, TSC TTS}) — hàng UL khớp variant ở location Label, hàng
   * thường ở location chính. Match variant theo cả tập này để không bỏ sót. File gộp nhiều xưởng
   * (CTKM): mỗi tag resolve riêng (xem importPriceSheet gom theo tag).
   *
   * <p>Location mặc định để tạo orphan (variant màu cụ thể chưa có ở location nào của tag). Ưu tiên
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
  private boolean upsertSheet(
      ProductVariant variant, ParsedPriceRow row, String sourceFile, PriceSource source) {
    VariantPriceSheet sheet =
        sheetRepository.findByVariantIdAndPriceSource(variant.getId(), source).orElse(null);
    boolean fresh = sheet == null;
    if (fresh) {
      sheet =
          VariantPriceSheet.builder().variantId(variant.getId()).priceSource(source).build();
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

  private void upsertTiers(
      String variantId, Map<TierCode, BigDecimal> tiers, PriceSource source, boolean fresh) {
    tiers.forEach(
        (code, price) -> {
          if (price == null) {
            return;
          }
          VariantTierPrice entity =
              fresh
                  ? VariantTierPrice.builder()
                      .variantId(variantId)
                      .tierCode(code)
                      .priceSource(source)
                      .build()
                  : tierRepository
                      .findByVariantIdAndTierCodeAndPriceSource(variantId, code, source)
                      .orElseGet(
                          () ->
                              VariantTierPrice.builder()
                                  .variantId(variantId)
                                  .tierCode(code)
                                  .priceSource(source)
                                  .build());
          entity.setPrice(scale2(price));
          tierRepository.save(entity);
        });
  }

  private void upsertSideFees(
      String variantId, Map<String, BigDecimal> sideFees, PriceSource source, boolean fresh) {
    sideFees.forEach(
        (type, amount) -> {
          if (amount == null) {
            return;
          }
          VariantSideFee entity =
              fresh
                  ? VariantSideFee.builder()
                      .variantId(variantId)
                      .feeType(type)
                      .priceSource(source)
                      .build()
                  : sideFeeRepository
                      .findByVariantIdAndFeeTypeAndPriceSource(variantId, type, source)
                      .orElseGet(
                          () ->
                              VariantSideFee.builder()
                                  .variantId(variantId)
                                  .feeType(type)
                                  .priceSource(source)
                                  .build());
          entity.setAmount(scale2(amount));
          sideFeeRepository.save(entity);
        });
  }

  private void upsertAddons(
      String variantId, List<AddonValue> addons, PriceSource source, boolean fresh) {
    for (AddonValue addon : addons) {
      AddonType type = addon.type();
      VariantAddonFee entity =
          fresh
              ? VariantAddonFee.builder()
                  .variantId(variantId)
                  .addonType(type)
                  .priceSource(source)
                  .build()
              : addonRepository
                  .findByVariantIdAndAddonTypeAndPriceSource(variantId, type, source)
                  .orElseGet(
                      () ->
                          VariantAddonFee.builder()
                              .variantId(variantId)
                              .addonType(type)
                              .priceSource(source)
                              .build());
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
  /** Xoá sạch mọi dòng giá nguồn PROMOTION (5 bảng) — dùng cho full-replace khi import file KM. */
  private void clearPromotionPrices() {
    tierRepository.deleteByPriceSource(PriceSource.PROMOTION);
    sideFeeRepository.deleteByPriceSource(PriceSource.PROMOTION);
    addonRepository.deleteByPriceSource(PriceSource.PROMOTION);
    shippingRepository.deleteByPriceSource(PriceSource.PROMOTION);
    sheetRepository.deleteByPriceSource(PriceSource.PROMOTION);
  }

  private void persistZoneMembers(String tag, List<ZoneDef> zones, PriceSource source) {
    zoneMemberRepository.deleteByTagAndPriceSource(tag, source);
    for (ZoneDef zone : zones) {
      for (String code : zone.members()) {
        zoneMemberRepository.save(
            ShippingZoneMember.builder()
                .tag(tag)
                .memberCode(code)
                .zoneKey(zone.zoneKey())
                .kind(zone.kind())
                .priceSource(source)
                .build());
      }
    }
  }

  private void upsertShipping(
      String variantId, List<ShippingValue> shippingPrices, PriceSource source, boolean fresh) {
    for (ShippingValue ship : shippingPrices) {
      VariantShippingPrice entity =
          fresh
              ? VariantShippingPrice.builder()
                  .variantId(variantId)
                  .method(ship.method())
                  .zone(ship.zone())
                  .priceSource(source)
                  .build()
              : shippingRepository
                  .findByVariantIdAndMethodAndZoneAndPriceSource(
                      variantId, ship.method(), ship.zone(), source)
                  .orElseGet(
                      () ->
                          VariantShippingPrice.builder()
                              .variantId(variantId)
                              .method(ship.method())
                              .zone(ship.zone())
                              .priceSource(source)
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
