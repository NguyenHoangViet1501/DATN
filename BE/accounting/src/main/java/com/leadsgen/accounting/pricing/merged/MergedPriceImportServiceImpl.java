package com.leadsgen.accounting.pricing.merged;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.ShippingZoneMemberRepository;
import com.leadsgen.accounting.pricing.VariantAddonFeeRepository;
import com.leadsgen.accounting.pricing.VariantPriceSheetRepository;
import com.leadsgen.accounting.pricing.VariantShippingPriceRepository;
import com.leadsgen.accounting.pricing.VariantSideFeeRepository;
import com.leadsgen.accounting.pricing.VariantTierPriceRepository;
import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingZoneMember;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.domain.VariantAddonFee;
import com.leadsgen.accounting.pricing.domain.VariantPriceSheet;
import com.leadsgen.accounting.pricing.domain.VariantShippingPrice;
import com.leadsgen.accounting.pricing.domain.VariantSideFee;
import com.leadsgen.accounting.pricing.domain.VariantTierPrice;
import com.leadsgen.accounting.pricing.exception.PriceImportException;
import com.leadsgen.accounting.pricing.merged.dto.MergedImportResultResponse;
import com.leadsgen.accounting.pricing.merged.parse.MergedPriceParser;
import com.leadsgen.accounting.pricing.merged.parse.ParsedMergedRow;
import com.leadsgen.accounting.pricing.merged.parse.ParsedMergedSheet;
import com.leadsgen.accounting.pricing.parse.AddonValue;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import com.leadsgen.accounting.pricing.parse.ZoneDef;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import jakarta.persistence.EntityManager;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashSet;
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
 * Import file "giá đầy đủ" (MERGED) — luồng RIÊNG, không dùng chung parser/service file cũ. Match
 * variant theo SKU (batch-load); SKU chưa có → tạo Product + ProductVariant kèm location (cột cuối
 * file). Ghi giá {@code price_source=MERGED}. RULE date_version: SKU đã có giá MERGED với
 * date_version MỚI HƠN file đang import → BỎ QUA variant đó (file mới hơn thắng). Ghi theo lô (mỗi
 * {@link #CHUNK_SIZE} dòng = 1 transaction). Tiền 2 chữ số, rate 4 chữ số, HALF_UP.
 */
@Service
@RequiredArgsConstructor
public class MergedPriceImportServiceImpl implements MergedPriceImportService {

  private static final Logger log = LoggerFactory.getLogger(MergedPriceImportServiceImpl.class);
  private static final int CHUNK_SIZE = 50;
  private static final int SKU_LOOKUP_BATCH = 500;

  private final MergedPriceParser parser;
  private final ProductRepository productRepository;
  private final ProductVariantRepository variantRepository;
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
  public MergedImportResultResponse importMergedPriceSheet(
      byte[] content, String sourceFile, LocalDate dateVersion) {
    if (dateVersion == null) {
      throw new PriceImportException("Thiếu date_version khi import giá đầy đủ.");
    }
    ParsedMergedSheet sheet;
    try (Reader reader =
        new InputStreamReader(new ByteArrayInputStream(content), StandardCharsets.UTF_8)) {
      sheet = parser.parse(reader);
    } catch (java.io.IOException e) {
      throw new PriceImportException("Không đọc được file giá đầy đủ.", e);
    }
    List<ParsedMergedRow> rows = sheet.rows();

    Map<String, Location> labelToLocation = resolveLocations(rows);
    persistZoneMembers(labelToLocation, sheet.zones());

    Map<String, ProductVariant> variantBySku = loadVariantsBySku(rows);
    // date_version đang lưu của giá MERGED theo variant (gate file mới hơn thắng).
    Map<String, LocalDate> existingDate = loadExistingDateVersions(variantBySku.values());

    long startedAt = System.currentTimeMillis();
    int[] counters = new int[4]; // [0]=priced [1]=created [2]=skippedOlder [3]=rowSkipped
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
      List<ParsedMergedRow> chunk = rows.subList(from, Math.min(from + CHUNK_SIZE, rows.size()));
      tx.executeWithoutResult(
          s ->
              processChunk(
                  chunk, variantBySku, labelToLocation, existingDate, dateVersion, counters));
    }

    log.info(
        "Import giá đầy đủ {} (date {}): {} dòng — {} ghi giá, {} variant mới, {} bỏ (cũ hơn), {} bỏ"
            + " (thiếu SKU) ({} ms)",
        sourceFile,
        dateVersion,
        rows.size(),
        counters[0],
        counters[1],
        counters[2],
        counters[3],
        System.currentTimeMillis() - startedAt);
    return new MergedImportResultResponse(
        sourceFile, dateVersion, rows.size(), counters[0], counters[1], counters[2], counters[3]);
  }

  // ----- Location + zone -----

  private Map<String, Location> resolveLocations(List<ParsedMergedRow> rows) {
    Set<String> labels = new LinkedHashSet<>();
    for (ParsedMergedRow r : rows) {
      String l = norm(r.locationLabel());
      if (!l.isEmpty()) {
        labels.add(l);
      }
    }
    Map<String, Location> map = new HashMap<>();
    for (String label : labels) {
      // Cột location dạng "tag - name" (vd "matterhorn - tsc") → tra theo TAG (phần trước " - ").
      String tag = tagOf(label);
      List<Location> locs = locationRepository.findByTagIgnoreCase(tag);
      if (locs.isEmpty()) {
        log.warn(
            "File giá đầy đủ: tag '{}' (từ location '{}') không có trong DB → variant mới thiếu location",
            tag,
            label);
      } else {
        map.put(label, locs.get(0));
      }
    }
    return map;
  }

  /** "matterhorn - tsc" (tag - name) → "matterhorn". Không có " - " → cả chuỗi là tag. */
  private static String tagOf(String label) {
    int dash = label.indexOf(" - ");
    return (dash < 0 ? label : label.substring(0, dash)).trim();
  }

  /**
   * Ghi zone members (per-country) cho từng tag location của file, nguồn MERGED. Re-import
   * idempotent.
   */
  private void persistZoneMembers(Map<String, Location> labelToLocation, List<ZoneDef> zones) {
    Set<String> tags = new LinkedHashSet<>();
    labelToLocation.values().forEach(loc -> tags.add(loc.getTag()));
    if (tags.isEmpty() || zones.isEmpty()) {
      return;
    }
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(
            s -> {
              for (String tag : tags) {
                zoneMemberRepository.deleteByTagAndPriceSource(tag, PriceSource.MERGED);
                for (ZoneDef zone : zones) {
                  for (String code : zone.members()) {
                    zoneMemberRepository.save(
                        ShippingZoneMember.builder()
                            .tag(tag)
                            .memberCode(code)
                            .zoneKey(zone.zoneKey())
                            .kind(zone.kind())
                            .priceSource(PriceSource.MERGED)
                            .build());
                  }
                }
              }
            });
  }

  // ----- Batch load -----

  private Map<String, ProductVariant> loadVariantsBySku(List<ParsedMergedRow> rows) {
    List<String> skus =
        rows.stream()
            .map(ParsedMergedRow::sku)
            .filter(s -> s != null && !s.isBlank())
            .distinct()
            .toList();
    Map<String, ProductVariant> map = new HashMap<>();
    for (int from = 0; from < skus.size(); from += SKU_LOOKUP_BATCH) {
      List<String> batch = skus.subList(from, Math.min(from + SKU_LOOKUP_BATCH, skus.size()));
      variantRepository.findBySkuIn(batch).forEach(v -> map.putIfAbsent(v.getSku(), v));
    }
    return map;
  }

  private Map<String, LocalDate> loadExistingDateVersions(
      java.util.Collection<ProductVariant> variants) {
    List<String> ids = variants.stream().map(ProductVariant::getId).distinct().toList();
    Map<String, LocalDate> map = new HashMap<>();
    for (int from = 0; from < ids.size(); from += SKU_LOOKUP_BATCH) {
      List<String> batch = ids.subList(from, Math.min(from + SKU_LOOKUP_BATCH, ids.size()));
      sheetRepository
          .findByVariantIdInAndPriceSource(batch, PriceSource.MERGED)
          .forEach(
              sh -> {
                if (sh.getDateVersion() != null) {
                  map.put(sh.getVariantId(), sh.getDateVersion());
                }
              });
    }
    return map;
  }

  // ----- Chunk -----

  private void processChunk(
      List<ParsedMergedRow> chunk,
      Map<String, ProductVariant> variantBySku,
      Map<String, Location> labelToLocation,
      Map<String, LocalDate> existingDate,
      LocalDate dateVersion,
      int[] counters) {
    for (ParsedMergedRow row : chunk) {
      String sku = row.sku() == null ? "" : row.sku().trim();
      if (sku.isEmpty()) {
        counters[3]++;
        continue;
      }
      ProductVariant variant = variantBySku.get(sku);
      if (variant == null) {
        variant = createProductAndVariant(row, sku, labelToLocation);
        variantBySku.put(sku, variant);
        counters[1]++;
      }
      String variantId = variant.getId();
      // RULE date_version: đã có giá MERGED với ngày MỚI HƠN → bỏ qua (file mới hơn thắng).
      LocalDate existing = existingDate.get(variantId);
      if (existing != null && dateVersion.isBefore(existing)) {
        counters[2]++;
        continue;
      }
      boolean fresh =
          upsertSheet(
              variantId, variant.getProductShortcode(), variant.getLocationId(), row, dateVersion);
      upsertTiers(variantId, row.tierPrices(), fresh);
      upsertSideFees(variantId, row.sideFees(), fresh);
      upsertAddons(variantId, row.addons(), fresh);
      upsertShipping(variantId, row.shippingPrices(), fresh);
      existingDate.put(variantId, dateVersion);
      counters[0]++;
      entityManager.flush();
      entityManager.clear();
    }
  }

  /**
   * SKU chưa có → tạo Product (shortcode=SKU) + ProductVariant. File MERGED không có shortcode
   * riêng.
   */
  private ProductVariant createProductAndVariant(
      ParsedMergedRow row, String sku, Map<String, Location> labelToLocation) {
    if (productRepository.findByShortcode(sku).isEmpty()) {
      productRepository.save(
          Product.builder()
              .id("GEN-" + UUID.randomUUID())
              .shortcode(sku)
              .name(emptyToNull(row.productName()) == null ? sku : row.productName().trim())
              .category(emptyToNull(row.category()))
              .active(true)
              .build());
    }
    Location loc = labelToLocation.get(norm(row.locationLabel()));
    return variantRepository.save(
        ProductVariant.builder()
            .id("GEN-" + UUID.randomUUID())
            .sku(sku)
            .productShortcode(sku)
            .locationId(loc == null ? null : loc.getId())
            .sizeName(emptyToNull(row.size()))
            .colorName(emptyToNull(row.color()))
            .active(true)
            .build());
  }

  // ----- Upserts (nguồn MERGED) — tách riêng, không đụng PriceImport file cũ -----

  private boolean upsertSheet(
      String variantId,
      String shortcode,
      String locationId,
      ParsedMergedRow row,
      LocalDate dateVersion) {
    VariantPriceSheet sheet =
        sheetRepository.findByVariantIdAndPriceSource(variantId, PriceSource.MERGED).orElse(null);
    boolean fresh = sheet == null;
    if (fresh) {
      sheet =
          VariantPriceSheet.builder().variantId(variantId).priceSource(PriceSource.MERGED).build();
    }
    sheet.setLocationId(locationId);
    sheet.setProductShortcode(shortcode);
    sheet.setPoint(scale4(row.point()));
    sheet.setShippingGroup(row.shippingGroup());
    sheet.setDateVersion(dateVersion);
    sheetRepository.save(sheet);
    return fresh;
  }

  private void upsertTiers(String variantId, Map<TierCode, BigDecimal> tiers, boolean fresh) {
    tiers.forEach(
        (code, price) -> {
          if (price == null) {
            return;
          }
          VariantTierPrice e =
              fresh
                  ? VariantTierPrice.builder()
                      .variantId(variantId)
                      .tierCode(code)
                      .priceSource(PriceSource.MERGED)
                      .build()
                  : tierRepository
                      .findByVariantIdAndTierCodeAndPriceSource(variantId, code, PriceSource.MERGED)
                      .orElseGet(
                          () ->
                              VariantTierPrice.builder()
                                  .variantId(variantId)
                                  .tierCode(code)
                                  .priceSource(PriceSource.MERGED)
                                  .build());
          e.setPrice(scale2(price));
          tierRepository.save(e);
        });
  }

  private void upsertSideFees(String variantId, Map<String, BigDecimal> sideFees, boolean fresh) {
    sideFees.forEach(
        (type, amount) -> {
          if (amount == null) {
            return;
          }
          VariantSideFee e =
              fresh
                  ? VariantSideFee.builder()
                      .variantId(variantId)
                      .feeType(type)
                      .priceSource(PriceSource.MERGED)
                      .build()
                  : sideFeeRepository
                      .findByVariantIdAndFeeTypeAndPriceSource(variantId, type, PriceSource.MERGED)
                      .orElseGet(
                          () ->
                              VariantSideFee.builder()
                                  .variantId(variantId)
                                  .feeType(type)
                                  .priceSource(PriceSource.MERGED)
                                  .build());
          e.setAmount(scale2(amount));
          sideFeeRepository.save(e);
        });
  }

  private void upsertAddons(String variantId, List<AddonValue> addons, boolean fresh) {
    for (AddonValue addon : addons) {
      AddonType type = addon.type();
      VariantAddonFee e =
          fresh
              ? VariantAddonFee.builder()
                  .variantId(variantId)
                  .addonType(type)
                  .priceSource(PriceSource.MERGED)
                  .build()
              : addonRepository
                  .findByVariantIdAndAddonTypeAndPriceSource(variantId, type, PriceSource.MERGED)
                  .orElseGet(
                      () ->
                          VariantAddonFee.builder()
                              .variantId(variantId)
                              .addonType(type)
                              .priceSource(PriceSource.MERGED)
                              .build());
      e.setFirstAmount(scale2(addon.firstAmount()));
      e.setAddingAmount(scale2(addon.addingAmount()));
      addonRepository.save(e);
    }
  }

  private void upsertShipping(String variantId, List<ShippingValue> shippingPrices, boolean fresh) {
    for (ShippingValue ship : shippingPrices) {
      VariantShippingPrice e =
          fresh
              ? VariantShippingPrice.builder()
                  .variantId(variantId)
                  .method(ship.method())
                  .zone(ship.zone())
                  .priceSource(PriceSource.MERGED)
                  .build()
              : shippingRepository
                  .findByVariantIdAndMethodAndZoneAndPriceSource(
                      variantId, ship.method(), ship.zone(), PriceSource.MERGED)
                  .orElseGet(
                      () ->
                          VariantShippingPrice.builder()
                              .variantId(variantId)
                              .method(ship.method())
                              .zone(ship.zone())
                              .priceSource(PriceSource.MERGED)
                              .build());
      e.setFirstAmount(scale2(ship.firstAmount()));
      e.setAddingAmount(scale2(ship.addingAmount()));
      shippingRepository.save(e);
    }
  }

  // ----- Helpers -----

  private static String norm(String s) {
    return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
  }

  private static String emptyToNull(String s) {
    return (s == null || s.isBlank()) ? null : s.trim();
  }

  private static BigDecimal scale2(BigDecimal v) {
    return v == null ? null : v.setScale(2, RoundingMode.HALF_UP);
  }

  private static BigDecimal scale4(BigDecimal v) {
    return v == null ? null : v.setScale(4, RoundingMode.HALF_UP);
  }
}
