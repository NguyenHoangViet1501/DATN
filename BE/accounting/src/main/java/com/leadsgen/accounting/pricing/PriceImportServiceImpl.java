package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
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
import java.util.UUID;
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

  /**
   * Bối cảnh ghi 1 lần import: nguồn giá, batch (= jobId), tên file, và cửa sổ giá xưởng. FACTORY
   * dùng {@code window} (apply_from bắt buộc) làm khóa version theo cửa sổ; KM thì {@code window} =
   * null và đọc cửa sổ từ note trong file (như cũ).
   */
  private record WriteCtx(PriceSource source, UUID jobId, String sourceFile, ImportWindow window) {

    boolean isFactory() {
      return source == PriceSource.FACTORY;
    }

    /**
     * Khoá window cho dòng giá của XƯỞNG = start chọn ở form. KM lấy theo TỪNG DÒNG (note "Apply
     * from") nên không dùng hàm này — xem {@code rowApplyFrom}.
     */
    java.time.LocalDateTime valueApplyFrom() {
      return isFactory() && window != null ? window.applyFrom() : null;
    }
  }

  @Override
  public ImportSummaryResponse importPriceSheet(
      InputStream input, String sourceFile, PriceSource source, UUID jobId, ImportWindow window) {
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
    WriteCtx writeCtx = new WriteCtx(source, jobId, sourceFile, window);

    // KM KHÔNG còn full-replace: mỗi lần import là MỘT ĐỢT (cửa sổ) mới, đợt cũ giữ nguyên active
    // nên đơn của kỳ cũ vẫn tính đúng giá của kỳ đó. Sản phẩm không có trong file = KHÔNG đổi gì
    // (trước đây bị tắt sạch). Muốn kết thúc KM thì import lại đúng đợt đó kèm note "Apply to".
    // Xưởng: vẫn soft-delete theo từng variant được chạm — xem deactivateOldVersions.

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
                processChunk(chunk, locationIds, primaryLocation, explicitColors, writeCtx, stats));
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
      WriteCtx ctx,
      ImportStats stats) {
    for (ParsedPriceRow row : chunk) {
      stats.incRows();
      processRow(row, locationIds, primaryLocation, explicitColors, ctx, stats);
      entityManager.flush();
      entityManager.clear();
    }
  }

  private void processRow(
      ParsedPriceRow row,
      List<String> locationIds,
      String primaryLocation,
      Map<String, Set<String>> explicitColors,
      WriteCtx ctx,
      ImportStats stats) {
    // KM: mỗi dòng mang cửa sổ riêng (note "Apply from") → BẮT BUỘC có, vì đó là khoá đợt. Thiếu
    // thì bỏ dòng kèm lý do, KHÔNG ghi null: null là "đợt nền" của dữ liệu cũ, ghi thêm bản null
    // nữa sẽ thành 2 đợt nền trùng nhau mà unique key không chặn được (NULL != NULL trong MySQL).
    java.time.LocalDateTime rowApplyFrom = rowApplyFrom(row, ctx);
    if (!ctx.isFactory() && rowApplyFrom == null) {
      stats.skip(
          row.shortcode(),
          String.join(",", row.sizeNames()),
          row.color(),
          row.rowNumber(),
          "giá KM thiếu note \"Apply from\" — không xác định được đợt áp dụng");
      return;
    }
    List<ProductVariant> variants =
        variantResolver.resolve(row, locationIds, primaryLocation, explicitColors, stats);
    for (ProductVariant variant : variants) {
      // SOFT-DELETE bản giá cũ của variant (5 bảng) Ở NGUỒN NÀY — chỉ chạy 1 lần/variant/import
      // (variant chạm nhiều dòng vẫn an toàn). Chạy NGAY (bulk update) trước khi ghi bản mới để bản
      // cũ về active=0, tránh đụng unique 1-active-per-key. Bản giữ lại để truy ngược lịch sử.
      // FACTORY: chỉ tắt bản CÙNG WINDOW (apply_from) → các window khác giữ nguyên cùng tồn tại.
      if (stats.markForDeactivation(variant.getId())) {
        deactivateOldVersions(variant.getId(), ctx, rowApplyFrom);
      }
      // fresh = chưa có price sheet ACTIVE cho variant Ở NGUỒN/WINDOW NÀY → bỏ luôn các findBy con
      // (insert thẳng). Sau deactivate, lần đầu chạm → fresh=true; dòng sau cùng variant →
      // fresh=false
      // (update bản vừa ghi). Mọi bản ghi đều gắn batch_id = jobId.
      boolean fresh = upsertSheet(variant, row, ctx, rowApplyFrom);
      upsertTiers(variant.getId(), row.tierPrices(), ctx, fresh, rowApplyFrom);
      upsertSideFees(variant.getId(), row.sideFees(), ctx, fresh, rowApplyFrom);
      upsertAddons(variant.getId(), row.addons(), ctx, fresh, rowApplyFrom);
      upsertShipping(variant.getId(), row.shippingPrices(), ctx, fresh, rowApplyFrom);
    }
    stats.addPriced(variants.size());
  }

  /**
   * Tắt (active=0) mọi bản giá đang hiệu lực của 1 variant theo nguồn — chạy NGAY qua bulk UPDATE
   * (JPQL @Modifying) nên đẩy thẳng xuống DB trước các INSERT bản mới (flush cuối dòng). Nhờ vậy
   * partial-unique (1 active/key) không bị đụng. Giữ row cũ làm lịch sử (không xoá).
   */
  private void deactivateOldVersions(
      String variantId, WriteCtx ctx, java.time.LocalDateTime applyFrom) {
    // Tắt theo WINDOW (apply_from) cho CẢ hai nguồn: re-import một đợt chỉ đụng đúng đợt đó, các
    // đợt khác của variant giữ nguyên. KM trước đây tắt sạch mọi đợt (full-replace) nên kỳ cũ mất
    // giá — xem javadoc phương thức.
    sheetRepository.deactivateActive(variantId, ctx.source(), applyFrom);
    tierRepository.deactivateActive(variantId, ctx.source(), applyFrom);
    sideFeeRepository.deactivateActive(variantId, ctx.source(), applyFrom);
    addonRepository.deactivateActive(variantId, ctx.source(), applyFrom);
    shippingRepository.deactivateActive(variantId, ctx.source(), applyFrom);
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
      ProductVariant variant, ParsedPriceRow row, WriteCtx ctx, java.time.LocalDateTime applyFrom) {
    PriceSource source = ctx.source();
    // Tra theo (variant, nguồn, ĐỢT): KM giờ cũng nhiều đợt như giá xưởng nên phải khoá theo
    // apply_from, nếu không import đợt mới sẽ ghi đè header của đợt cũ.
    VariantPriceSheet sheet =
        sheetRepository
            .findByVariantIdAndPriceSourceAndApplyFrom(variant.getId(), source, applyFrom)
            .orElse(null);
    boolean fresh = sheet == null;
    if (fresh) {
      sheet = VariantPriceSheet.builder().variantId(variant.getId()).priceSource(source).build();
    }
    sheet.setLocationId(variant.getLocationId());
    sheet.setProductShortcode(variant.getProductShortcode());
    sheet.setPoint(scale4(row.point()));
    sheet.setMarkupRate(scale4(row.markupRate()));
    // Tax / Shipping Group: parser bỏ qua (không quan tâm) → luôn null; clear trên cả re-import.
    sheet.setTax(row.tax());
    sheet.setShippingGroup(row.shippingGroup());
    sheet.setSourceFile(ctx.sourceFile());
    sheet.setBatchId(ctx.jobId());
    // FACTORY: cửa sổ từ form (start bắt buộc, end tùy chọn) → version theo window, đối soát chọn
    // theo payment_date. KM (PROMOTION): cửa sổ đọc từ note "Apply from" trong file (như cũ).
    if (ctx.isFactory()) {
      sheet.setApplyFrom(ctx.window().applyFrom());
      sheet.setApplyTo(ctx.window().applyTo());
    } else {
      sheet.setApplyFrom(applyFrom);
      sheet.setApplyTo(atStartOfDay(row.applyTo()));
    }
    sheetRepository.save(sheet);
    return fresh;
  }

  /**
   * Đợt (cửa sổ) của MỘT dòng: giá xưởng lấy start từ form, giá KM lấy note "Apply from" của chính
   * dòng đó. Đây là khoá đợt cho cả 5 bảng giá + header.
   */
  private static java.time.LocalDateTime rowApplyFrom(ParsedPriceRow row, WriteCtx ctx) {
    return ctx.isFactory() ? ctx.valueApplyFrom() : atStartOfDay(row.applyFrom());
  }

  /** KM: note "Apply from" parse ra LocalDate → lưu LocalDateTime (đầu ngày). NULL giữ NULL. */
  private static java.time.LocalDateTime atStartOfDay(java.time.LocalDate date) {
    return date == null ? null : date.atStartOfDay();
  }

  private void upsertTiers(
      String variantId,
      Map<TierCode, BigDecimal> tiers,
      WriteCtx ctx,
      boolean fresh,
      java.time.LocalDateTime applyFrom) {
    PriceSource source = ctx.source();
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
                      .applyFrom(applyFrom)
                      .build()
                  : findTier(variantId, code, ctx)
                      .orElseGet(
                          () ->
                              VariantTierPrice.builder()
                                  .variantId(variantId)
                                  .tierCode(code)
                                  .priceSource(source)
                                  .applyFrom(applyFrom)
                                  .build());
          entity.setPrice(scale2(price));
          entity.setBatchId(ctx.jobId());
          entity.setApplyFrom(applyFrom);
          tierRepository.save(entity);
        });
  }

  private java.util.Optional<VariantTierPrice> findTier(
      String variantId, TierCode code, WriteCtx ctx) {
    return ctx.isFactory()
        ? tierRepository.findByVariantIdAndTierCodeAndPriceSourceAndApplyFrom(
            variantId, code, ctx.source(), ctx.valueApplyFrom())
        : tierRepository.findByVariantIdAndTierCodeAndPriceSource(variantId, code, ctx.source());
  }

  private void upsertSideFees(
      String variantId,
      Map<String, BigDecimal> sideFees,
      WriteCtx ctx,
      boolean fresh,
      java.time.LocalDateTime applyFrom) {
    PriceSource source = ctx.source();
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
                      .applyFrom(applyFrom)
                      .build()
                  : findSideFee(variantId, type, ctx)
                      .orElseGet(
                          () ->
                              VariantSideFee.builder()
                                  .variantId(variantId)
                                  .feeType(type)
                                  .priceSource(source)
                                  .applyFrom(applyFrom)
                                  .build());
          entity.setAmount(scale2(amount));
          entity.setBatchId(ctx.jobId());
          entity.setApplyFrom(applyFrom);
          sideFeeRepository.save(entity);
        });
  }

  private java.util.Optional<VariantSideFee> findSideFee(
      String variantId, String type, WriteCtx ctx) {
    return ctx.isFactory()
        ? sideFeeRepository.findByVariantIdAndFeeTypeAndPriceSourceAndApplyFrom(
            variantId, type, ctx.source(), ctx.valueApplyFrom())
        : sideFeeRepository.findByVariantIdAndFeeTypeAndPriceSource(variantId, type, ctx.source());
  }

  private void upsertAddons(
      String variantId,
      List<AddonValue> addons,
      WriteCtx ctx,
      boolean fresh,
      java.time.LocalDateTime applyFrom) {
    PriceSource source = ctx.source();
    for (AddonValue addon : addons) {
      String type = addon.type();
      VariantAddonFee entity =
          fresh
              ? VariantAddonFee.builder()
                  .variantId(variantId)
                  .addonType(type)
                  .priceSource(source)
                  .applyFrom(applyFrom)
                  .build()
              : findAddon(variantId, type, ctx)
                  .orElseGet(
                      () ->
                          VariantAddonFee.builder()
                              .variantId(variantId)
                              .addonType(type)
                              .priceSource(source)
                              .applyFrom(applyFrom)
                              .build());
      entity.setFirstAmount(scale2(addon.firstAmount()));
      entity.setAddingAmount(scale2(addon.addingAmount()));
      entity.setBatchId(ctx.jobId());
      entity.setApplyFrom(applyFrom);
      addonRepository.save(entity);
    }
  }

  private java.util.Optional<VariantAddonFee> findAddon(
      String variantId, String type, WriteCtx ctx) {
    return ctx.isFactory()
        ? addonRepository.findByVariantIdAndAddonTypeAndPriceSourceAndApplyFrom(
            variantId, type, ctx.source(), ctx.valueApplyFrom())
        : addonRepository.findByVariantIdAndAddonTypeAndPriceSource(variantId, type, ctx.source());
  }

  /**
   * Ghi đè membership zone của file theo TAG (1 bộ dùng chung cho mọi location cùng tag). Xoá sạch
   * rồi insert lại để re-import idempotent. Chỉ US_STATE &amp; nhóm COUNTRY có member; US/WW
   * fallback ở resolver nên bỏ qua.
   */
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
      String variantId,
      List<ShippingValue> shippingPrices,
      WriteCtx ctx,
      boolean fresh,
      java.time.LocalDateTime applyFrom) {
    PriceSource source = ctx.source();
    for (ShippingValue ship : shippingPrices) {
      VariantShippingPrice entity =
          fresh
              ? VariantShippingPrice.builder()
                  .variantId(variantId)
                  .method(ship.method())
                  .zone(ship.zone())
                  .priceSource(source)
                  .applyFrom(applyFrom)
                  .build()
              : findShipping(variantId, ship, ctx)
                  .orElseGet(
                      () ->
                          VariantShippingPrice.builder()
                              .variantId(variantId)
                              .method(ship.method())
                              .zone(ship.zone())
                              .priceSource(source)
                              .applyFrom(applyFrom)
                              .build());
      entity.setFirstAmount(scale2(ship.firstAmount()));
      entity.setAddingAmount(scale2(ship.addingAmount()));
      entity.setBatchId(ctx.jobId());
      entity.setApplyFrom(applyFrom);
      shippingRepository.save(entity);
    }
  }

  private java.util.Optional<VariantShippingPrice> findShipping(
      String variantId, ShippingValue ship, WriteCtx ctx) {
    return ctx.isFactory()
        ? shippingRepository.findByVariantIdAndMethodAndZoneAndPriceSourceAndApplyFrom(
            variantId, ship.method(), ship.zone(), ctx.source(), ctx.valueApplyFrom())
        : shippingRepository.findByVariantIdAndMethodAndZoneAndPriceSource(
            variantId, ship.method(), ship.zone(), ctx.source());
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
