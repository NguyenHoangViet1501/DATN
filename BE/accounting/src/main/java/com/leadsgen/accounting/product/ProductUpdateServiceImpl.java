package com.leadsgen.accounting.product;

import com.leadsgen.accounting.category.CategoryRepository;
import com.leadsgen.accounting.category.domain.Category;
import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.VariantAddonFeeRepository;
import com.leadsgen.accounting.pricing.VariantPriceSheetRepository;
import com.leadsgen.accounting.pricing.VariantShippingPriceRepository;
import com.leadsgen.accounting.pricing.VariantSideFeeRepository;
import com.leadsgen.accounting.pricing.VariantTierPriceRepository;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.product.dto.ProductUpdateDetail;
import com.leadsgen.accounting.product.dto.ProductUpdateSummary;
import com.leadsgen.accounting.product.parse.ParsedProductRow;
import com.leadsgen.accounting.product.parse.ParsedProductSheet;
import com.leadsgen.accounting.product.parse.ProductUpdateParser;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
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
 * Đối chiếu file master "Update sản phẩm" (nguồn data server — chính xác) ngoài transaction, rồi xử
 * lý theo LÔ ({@link #CHUNK_SIZE} dòng = 1 transaction, §1.11/§1.21) để không giữ connection lâu.
 * Mỗi dòng khớp variant theo ĐỊNH DANH LOGIC (shortcode + size + màu + location) — sku là thuộc
 * tính có thể đổi nên KHÔNG dùng làm khóa: khớp được thì gom bản trùng (giữ cái CÓ GIÁ, xoá bản dư
 * không giá) + đổi sku chuẩn; không khớp logic thì thử theo variant_id; vẫn không có → tạo mới + bù
 * product/category/location còn thiếu. Giá gắn theo variant_id nên đổi sku tại chỗ KHÔNG mất giá;
 * KHÔNG đụng bảng giá. Re-import idempotent (đã chuẩn → unchanged).
 */
@Service
@RequiredArgsConstructor
public class ProductUpdateServiceImpl implements ProductUpdateService {

  private static final Logger log = LoggerFactory.getLogger(ProductUpdateServiceImpl.class);
  private static final int CHUNK_SIZE = 200;
  private static final int MAX_SKIP_REASONS = 50;
  private static final int MAX_DETAIL = 1000;

  private final ProductUpdateParser parser;
  private final ProductVariantRepository variantRepository;
  private final ProductRepository productRepository;
  private final CategoryRepository categoryRepository;
  private final LocationRepository locationRepository;
  private final VariantPriceSheetRepository priceSheetRepository;
  private final VariantTierPriceRepository tierPriceRepository;
  private final VariantSideFeeRepository sideFeeRepository;
  private final VariantAddonFeeRepository addonFeeRepository;
  private final VariantShippingPriceRepository shippingPriceRepository;
  private final EntityManager entityManager;
  private final PlatformTransactionManager transactionManager;

  @Override
  public ProductUpdateSummary importProductUpdate(byte[] content, String sourceFile, UUID jobId) {
    return importParsedSheet(parser.parse(content), sourceFile, jobId);
  }

  @Override
  public ProductUpdateSummary importParsedSheet(
      ParsedProductSheet sheet, String sourceFile, UUID jobId) {
    List<ParsedProductRow> rows = sheet.rows();
    log.info(
        "Bắt đầu cập nhật {} dòng sản phẩm (nguồn {}, job {})", rows.size(), sourceFile, jobId);

    Counters counters = new Counters();
    List<String> skipReasons = new ArrayList<>(sheet.skipReasons());
    Set<String> importedShortcodes = new HashSet<>();
    Set<String> importedLocationIds = new HashSet<>();
    for (ParsedProductRow row : rows) {
      if (row.shortcode() != null) {
        importedShortcodes.add(row.shortcode());
      }
      if (row.locationId() != null) {
        importedLocationIds.add(row.locationId());
      }
    }

    long startedAt = System.currentTimeMillis();
    TransactionTemplate tx = new TransactionTemplate(transactionManager);
    for (int from = 0; from < rows.size(); from += CHUNK_SIZE) {
      List<ParsedProductRow> chunk = rows.subList(from, Math.min(from + CHUNK_SIZE, rows.size()));
      tx.executeWithoutResult(status -> processChunk(chunk, counters, skipReasons));
    }
    tx.executeWithoutResult(
        status -> cleanupStaleVariants(importedShortcodes, importedLocationIds, counters));
    log.info(
        "Hoàn tất cập nhật sản phẩm: tạo {} variant / {} product / {} category / {} location,"
            + " update {} location tag / {} SKU, giữ nguyên {}, bỏ qua {} ({} ms)",
        counters.variantsCreated,
        counters.productsCreated,
        counters.categoriesCreated,
        counters.locationsCreated,
        counters.locationsUpdated,
        counters.variantsUpdated,
        counters.variantsUnchanged,
        sheet.skipped() + counters.mismatchSkipped,
        System.currentTimeMillis() - startedAt);
    return new ProductUpdateSummary(
        sourceFile,
        rows.size() + sheet.skipped(),
        counters.variantsCreated,
        counters.variantsUpdated,
        counters.variantsUnchanged,
        counters.productsCreated,
        counters.categoriesCreated,
        counters.locationsCreated,
        counters.locationsUpdated,
        sheet.skipped() + counters.mismatchSkipped,
        skipReasons,
        counters.details);
  }

  /** flush+clear mỗi dòng để giữ persistence context nhỏ (O(n)). */
  private void processChunk(
      List<ParsedProductRow> chunk, Counters counters, List<String> skipReasons) {
    for (ParsedProductRow row : chunk) {
      upsertRow(row, counters, skipReasons);
      entityManager.flush();
      entityManager.clear();
    }
  }

  /**
   * Khớp variant theo ĐỊNH DANH LOGIC (shortcode + size + màu + location) — sku là thuộc tính có
   * thể đổi nên KHÔNG dùng làm khóa. Khớp được → gom bản trùng + sửa sku chuẩn (kể cả variant do
   * import giá tự tạo với sku đoán). Không khớp logic → thử theo variant_id (DB seed cùng nguồn);
   * vẫn không có → tạo mới.
   */
  private void upsertRow(ParsedProductRow row, Counters counters, List<String> skipReasons) {
    syncLocation(row, counters);
    List<ProductVariant> sameKey = findLogicalGroup(row);
    if (!sameKey.isEmpty()) {
      reconcileLogicalGroup(sameKey, row, counters, skipReasons);
      return;
    }
    ProductVariant byId = variantRepository.findById(row.variantId()).orElse(null);
    if (byId != null) {
      updateById(byId, row, counters, skipReasons);
      return;
    }
    createBrandNew(row, counters, skipReasons);
  }

  /**
   * Tìm group variant cùng định danh logic; thiếu 1 thành phần khóa → trả rỗng (chuyển nhánh khác).
   */
  private List<ProductVariant> findLogicalGroup(ParsedProductRow row) {
    if (row.shortcode() == null
        || row.locationId() == null
        || row.size() == null
        || row.color() == null) {
      return List.of();
    }
    return variantRepository.findByProductShortcodeAndSizeNameAndColorNameAndLocationId(
        row.shortcode(), row.size(), row.color(), row.locationId());
  }

  /**
   * 1 định danh logic chỉ nên có 1 variant. Giữ lại cái CÓ GIÁ (giá gắn theo variant_id → đổi sku
   * tại chỗ không mất giá), xoá các bản trùng KHÔNG giá (vd lần import trước tạo dư), rồi đặt sku
   * chuẩn.
   */
  private void reconcileLogicalGroup(
      List<ProductVariant> group,
      ParsedProductRow row,
      Counters counters,
      List<String> skipReasons) {
    ProductVariant keep = pickKeep(group);
    boolean removedDup = removeRedundant(group, keep, counters);
    boolean skuChanged = applyStandardSku(keep, row, skipReasons, counters);
    if (skuChanged || removedDup) {
      counters.variantsUpdated++;
    } else {
      counters.variantsUnchanged++;
    }
  }

  /** Ưu tiên giữ variant CÓ giá (header price sheet); không có thì giữ cái đầu. */
  private ProductVariant pickKeep(List<ProductVariant> group) {
    return group.stream()
        .filter(v -> priceSheetRepository.existsByVariantId(v.getId()))
        .findFirst()
        .orElse(group.get(0));
  }

  /** Xoá bản trùng KHÔNG giá; flush DELETE ngay để tránh vỡ uk_variant_sku_location khi đổi sku. */
  private boolean removeRedundant(
      List<ProductVariant> group, ProductVariant keep, Counters counters) {
    boolean removed = false;
    for (ProductVariant v : group) {
      if (v.getId().equals(keep.getId()) || priceSheetRepository.existsByVariantId(v.getId())) {
        continue; // chính nó hoặc bản có giá (bất thường) → giữ, không xoá để khỏi mất giá
      }
      variantRepository.delete(v);
      counters.detail(
          ProductUpdateDetail.variantDeleted(
              v.getProductShortcode(),
              v.getSku(),
              v.getId(),
              v.getLocationId(),
              "xoá bản trùng định danh không giá"));
      removed = true;
    }
    if (removed) {
      entityManager.flush();
    }
    return removed;
  }

  /** Đặt sku chuẩn cho variant giữ lại; chặn nếu sku mới đã thuộc variant khác cùng location. */
  private boolean applyStandardSku(
      ProductVariant keep, ParsedProductRow row, List<String> skipReasons, Counters counters) {
    if (keep.getSku().equals(row.sku())) {
      return false;
    }
    if (skuLocationTakenByOther(row.sku(), keep.getLocationId(), keep.getId())) {
      String reason =
          "dòng %d: SKU %s đã thuộc variant khác cùng location → giữ nguyên sku cũ"
              .formatted(row.rowNumber(), row.sku());
      addReason(skipReasons, reason);
      counters.detail(
          ProductUpdateDetail.skipped(row.rowNumber(), row.shortcode(), keep.getId(), reason));
      return false;
    }
    String oldSku = keep.getSku();
    keep.setSku(row.sku());
    variantRepository.save(keep);
    counters.detail(
        ProductUpdateDetail.skuUpdated(
            row.rowNumber(),
            row.shortcode(),
            keep.getId(),
            keep.getLocationId(),
            oldSku,
            row.sku()));
    return true;
  }

  /**
   * Khớp theo variant_id (không khớp được định danh logic): chỉ đổi sku khi size + màu khớp (guard
   * chống file lệch) và sku mới chưa bị variant khác chiếm. KHÔNG đụng bảng giá.
   */
  private void updateById(
      ProductVariant variant, ParsedProductRow row, Counters counters, List<String> skipReasons) {
    if (!matches(variant.getSizeName(), row.size())
        || !matches(variant.getColorName(), row.color())) {
      counters.mismatchSkipped++;
      String reason =
          "dòng %d: variant %s có size/màu không khớp file → bỏ qua"
              .formatted(row.rowNumber(), row.variantId());
      addReason(skipReasons, reason);
      counters.detail(
          ProductUpdateDetail.skipped(
              row.rowNumber(), variant.getProductShortcode(), variant.getId(), reason));
      return;
    }
    if (variant.getSku().equals(row.sku())) {
      counters.variantsUnchanged++;
      return;
    }
    if (skuLocationTakenByOther(row.sku(), variant.getLocationId(), variant.getId())) {
      counters.mismatchSkipped++;
      String reason =
          "dòng %d: SKU %s đã tồn tại ở location này (variant khác) → bỏ qua"
              .formatted(row.rowNumber(), row.sku());
      addReason(skipReasons, reason);
      counters.detail(
          ProductUpdateDetail.skipped(
              row.rowNumber(), variant.getProductShortcode(), variant.getId(), reason));
      return;
    }
    String oldSku = variant.getSku();
    variant.setSku(row.sku());
    variantRepository.save(variant);
    counters.variantsUpdated++;
    counters.detail(
        ProductUpdateDetail.skuUpdated(
            row.rowNumber(),
            variant.getProductShortcode(),
            variant.getId(),
            variant.getLocationId(),
            oldSku,
            row.sku()));
  }

  /** Variant hoàn toàn mới: bù location/category/product còn thiếu rồi tạo theo id gốc. */
  private void createBrandNew(ParsedProductRow row, Counters counters, List<String> skipReasons) {
    if (row.shortcode() == null) {
      counters.mismatchSkipped++;
      String reason =
          "dòng %d: thiếu S_SHORT_CODE để tạo variant %s"
              .formatted(row.rowNumber(), row.variantId());
      addReason(skipReasons, reason);
      counters.detail(ProductUpdateDetail.skipped(row.rowNumber(), null, row.variantId(), reason));
      return;
    }
    if (skuLocationTakenByOther(row.sku(), row.locationId(), null)) {
      counters.mismatchSkipped++;
      String reason =
          "dòng %d: SKU %s đã tồn tại ở location này (variant khác định danh) → bỏ qua"
              .formatted(row.rowNumber(), row.sku());
      addReason(skipReasons, reason);
      counters.detail(ProductUpdateDetail.skipped(row.rowNumber(), row.shortcode(), null, reason));
      return;
    }
    ensureProduct(row, counters);
    variantRepository.save(
        ProductVariant.builder()
            .id(row.variantId())
            .productShortcode(row.shortcode())
            .locationId(row.locationId())
            .sku(row.sku())
            .sizeName(row.size())
            .colorName(row.color())
            .active(true)
            .build());
    counters.variantsCreated++;
    counters.detail(
        ProductUpdateDetail.variantCreated(
            row.rowNumber(), row.shortcode(), row.sku(), row.variantId(), row.locationId()));
  }

  /**
   * (sku, location) đã thuộc 1 variant KHÁC (id ≠ self; self null = bất kỳ)? Chặn vỡ trùng khóa.
   */
  private boolean skuLocationTakenByOther(String sku, String locationId, String selfId) {
    return locationId != null
        && variantRepository
            .findBySkuAndLocationId(sku, locationId)
            .filter(v -> !v.getId().equals(selfId))
            .isPresent();
  }

  /**
   * Đồng bộ location từ file master: tạo mới nếu chưa có, cập nhật name/info/tag nếu file có giá
   * trị khác DB. Gọi cho MỌI dòng (không chỉ createBrandNew) để đảm bảo tag luôn đúng khi location
   * chuyển nhóm (vd whitney → sierra).
   */
  private void syncLocation(ParsedProductRow row, Counters counters) {
    String id = row.locationId();
    if (id == null || counters.syncedLocationIds.contains(id)) {
      return;
    }
    Location existing = locationRepository.findById(id).orElse(null);
    if (existing == null) {
      locationRepository.save(
          Location.builder()
              .id(id)
              .name(row.locationName() == null ? id : row.locationName())
              .info(row.locationInfo())
              .tag(row.locationTag())
              .active(true)
              .build());
      counters.locationsCreated++;
      counters.detail(ProductUpdateDetail.locationCreated(id, row.locationName()));
      counters.syncedLocationIds.add(id);
      return;
    }
    boolean changed = false;
    if (row.locationName() != null && !row.locationName().equals(existing.getName())) {
      counters.detail(
          ProductUpdateDetail.locationUpdated(id, "name", existing.getName(), row.locationName()));
      existing.setName(row.locationName());
      changed = true;
    }
    if (row.locationInfo() != null && !Objects.equals(row.locationInfo(), existing.getInfo())) {
      counters.detail(
          ProductUpdateDetail.locationUpdated(id, "info", existing.getInfo(), row.locationInfo()));
      existing.setInfo(row.locationInfo());
      changed = true;
    }
    if (row.locationTag() != null && !Objects.equals(row.locationTag(), existing.getTag())) {
      counters.detail(
          ProductUpdateDetail.locationUpdated(id, "tag", existing.getTag(), row.locationTag()));
      existing.setTag(row.locationTag());
      changed = true;
    }
    if (changed) {
      locationRepository.save(existing);
      counters.locationsUpdated++;
    }
    counters.syncedLocationIds.add(id);
  }

  /** Tạo product nếu chưa có shortcode (shortcode là khóa logic của catalog); kèm bù category. */
  private void ensureProduct(ParsedProductRow row, Counters counters) {
    if (!productRepository.findByShortcode(row.shortcode()).isEmpty()) {
      return; // đã có (có thể tạo từ import giá) → giữ nguyên, không đụng
    }
    ensureCategory(row, counters);
    String id = row.productId() == null ? "GEN-" + row.shortcode() : row.productId();
    productRepository.save(
        Product.builder()
            .id(id)
            .shortcode(row.shortcode())
            .name(row.productName() == null ? row.shortcode() : row.productName())
            .category(row.categoryName())
            .categoryId(row.categoryId())
            .active(true)
            .build());
    counters.productsCreated++;
    counters.detail(
        ProductUpdateDetail.productCreated(
            row.shortcode(), row.productName() == null ? row.shortcode() : row.productName()));
  }

  /**
   * Tạo category nếu chưa có id; nếu trùng name (unique) với category khác → tái dùng, không tạo.
   */
  private void ensureCategory(ParsedProductRow row, Counters counters) {
    String id = row.categoryId();
    String name = row.categoryName();
    if (id == null || name == null || categoryRepository.existsById(id)) {
      return;
    }
    if (categoryRepository.findByName(name).isPresent()) {
      return; // name unique đã tồn tại (id khác) → tránh vi phạm ràng buộc
    }
    categoryRepository.save(Category.builder().id(id).name(name).active(true).build());
    counters.categoriesCreated++;
    counters.detail(ProductUpdateDetail.categoryCreated(name));
  }

  private void addReason(List<String> skipReasons, String reason) {
    if (skipReasons.size() < MAX_SKIP_REASONS) {
      skipReasons.add(reason);
    }
  }

  /** So khớp size/màu null-safe, bỏ qua hoa/thường + khoảng trắng. */
  private static boolean matches(String stored, String fromFile) {
    return normalize(stored).equals(normalize(fromFile));
  }

  private void cleanupStaleVariants(
      Set<String> importedShortcodes, Set<String> importedLocationIds, Counters counters) {
    if (importedShortcodes.isEmpty() || importedLocationIds.isEmpty()) {
      return;
    }
    List<Location> importedLocations = locationRepository.findAllById(importedLocationIds);
    Set<String> importedTags =
        importedLocations.stream()
            .map(Location::getTag)
            .filter(Objects::nonNull)
            .filter(t -> !t.isBlank())
            .collect(Collectors.toSet());
    if (importedTags.isEmpty()) {
      return;
    }
    List<String> cleanupLocationIds =
        locationRepository.findByTagIn(importedTags).stream()
            .map(Location::getId)
            .filter(id -> !importedLocationIds.contains(id))
            .toList();
    if (cleanupLocationIds.isEmpty()) {
      return;
    }
    List<ProductVariant> toDelete =
        variantRepository.findByProductShortcodeInAndLocationIdIn(
            importedShortcodes, cleanupLocationIds);
    if (toDelete.isEmpty()) {
      return;
    }
    List<String> variantIds = toDelete.stream().map(ProductVariant::getId).toList();
    for (ProductVariant v : toDelete) {
      counters.detail(
          ProductUpdateDetail.variantDeleted(
              v.getProductShortcode(),
              v.getSku(),
              v.getId(),
              v.getLocationId(),
              "cleanup: khác location nhưng cùng tag với location mới import"));
    }
    priceSheetRepository.deleteByVariantIdIn(variantIds);
    tierPriceRepository.deleteByVariantIdIn(variantIds);
    sideFeeRepository.deleteByVariantIdIn(variantIds);
    addonFeeRepository.deleteByVariantIdIn(variantIds);
    shippingPriceRepository.deleteByVariantIdIn(variantIds);

    variantRepository.deleteAllInBatch(toDelete);
    log.info(
        "Cleanup: Đã xoá {} variant cũ cùng tag nhưng khác location mới import của {} shortcodes",
        toDelete.size(),
        importedShortcodes.size());
  }

  private static String normalize(String s) {
    return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
  }

  /** Bộ đếm kết quả (mutable) gom qua các chunk transaction — đối tượng thường, không persist. */
  private static final class Counters {
    private int variantsCreated;
    private int variantsUpdated;
    private int variantsUnchanged;
    private int productsCreated;
    private int categoriesCreated;
    private int locationsCreated;
    private int locationsUpdated;
    private int mismatchSkipped;

    /**
     * Location đã đồng bộ trong lần import này — tránh query lặp (file thường ~vài nghìn dòng, chỉ
     * 1-2 location).
     */
    private final Set<String> syncedLocationIds = new HashSet<>();

    /** Lịch sử chi tiết từng thay đổi (cap để tránh phình bộ nhớ với file rất lớn). */
    private final List<ProductUpdateDetail> details = new ArrayList<>();

    void detail(ProductUpdateDetail d) {
      if (details.size() < MAX_DETAIL) {
        details.add(d);
      }
    }
  }
}
