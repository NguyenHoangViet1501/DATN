package com.leadsgen.accounting.pricing;

import com.leadsgen.accounting.pricing.parse.ParsedPriceRow;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Map 1 dòng giá → các product_variant trong tập location của tag (1 file phủ cả location chính lẫn
 * location Label). 3 nhánh khi resolve 1 (shortcode, size):
 *
 * <ol>
 *   <li><b>Đã có variant</b> → gán giá (All color = mọi màu; "The rest color" = các màu chưa được
 *       liệt kê; màu cụ thể = đúng màu).
 *   <li><b>Shortcode đã có nhưng THIẾU size/màu</b> → tạo bù: copy màu + sku từ size đầy đủ nhất
 *       (nhiều màu nhất) của shortcode đó tại location, đổi phần size trong sku.
 *   <li><b>Shortcode CHƯA có gì</b> → KHÔNG tạo product/variant (tránh SKU đoán bừa); chỉ ghi nhận
 *       vào job (shortcode + tên + xưởng) để tạo thủ công sau qua chức năng Update/sửa sản phẩm.
 * </ol>
 *
 * <p>Khớp màu cụ thể: ưu tiên <b>token màu trong SKU</b> ({@code
 * &lt;prefix&gt;-&lt;Color&gt;-&lt;size&gt;}), fallback {@code colorName}. Vì {@code colorName} ở
 * DB không nhất quán (vd SKU "...-ForestGreen-S" nhưng colorName lưu "Forest"), so theo SKU mới
 * khớp đúng. So sánh sau khi chuẩn hoá (bỏ dấu cách / ký tự đặc biệt, lowercase) và bằng <b>tuyệt
 * đối</b> để "Forest" không nhầm sang "Forest Green".
 *
 * <p>Mọi mục tạo mới đều ghi {@code reason} (flag) để sau cảnh báo người nhập.
 */
@Component
@RequiredArgsConstructor
public class VariantResolver {

  private static final Logger log = LoggerFactory.getLogger(VariantResolver.class);
  private static final int ID_MAX = 64;
  private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]");

  private final ProductRepository productRepository;
  private final ProductVariantRepository variantRepository;

  /**
   * Resolve toàn bộ size của 1 dòng. Dòng liệt kê nhiều màu ("A,B,C") → tách thành nhiều dòng 1
   * màu.
   *
   * @param explicitColors index {@code shortcode|size → tập màu (đã chuẩn hoá) được liệt kê tường
   *     minh} (xem {@link #buildExplicitColorIndex}); dùng để dòng "The rest color" loại trừ các
   *     màu đã có giá riêng.
   */
  public List<ProductVariant> resolve(
      ParsedPriceRow row,
      Collection<String> locationIds,
      String primaryLocationId,
      Map<String, Set<String>> explicitColors,
      ImportStats stats) {
    List<ProductVariant> out = new ArrayList<>();
    for (ParsedPriceRow r : explodeColors(row)) {
      for (String size : r.sizeNames()) {
        out.addAll(resolveSize(r, size, locationIds, primaryLocationId, explicitColors, stats));
      }
    }
    return out;
  }

  /**
   * Gom các màu được liệt kê tường minh theo (shortcode, size) — bỏ qua dòng "All color"/"The rest
   * color". Màu đã chuẩn hoá để so khớp ổn định. Dùng cho fan-out "The rest color".
   */
  public static Map<String, Set<String>> buildExplicitColorIndex(List<ParsedPriceRow> rows) {
    Map<String, Set<String>> index = new HashMap<>();
    for (ParsedPriceRow row : rows) {
      if (row.isAllColor() || row.isRestColor()) {
        continue;
      }
      for (ParsedPriceRow r : explodeColors(row)) {
        String color = normalizeColor(r.color());
        if (color.isEmpty()) {
          continue;
        }
        for (String size : r.sizeNames()) {
          index.computeIfAbsent(sizeKey(r.shortcode(), size), k -> new HashSet<>()).add(color);
        }
      }
    }
    return index;
  }

  /**
   * "All color" hoặc 1 màu → giữ nguyên 1 dòng. Cột Color liệt kê nhiều màu "Ash,Black,..." (vd
   * Denali) → tách mỗi màu thành 1 dòng để áp giá cho từng màu (tránh lưu cả chuỗi làm color_name).
   */
  private static List<ParsedPriceRow> explodeColors(ParsedPriceRow row) {
    String color = row.color();
    if (row.isAllColor() || color == null || !color.contains(",")) {
      return List.of(row);
    }
    return Arrays.stream(color.split(","))
        .map(String::trim)
        .filter(s -> !s.isEmpty())
        .map(row::withColor)
        .toList();
  }

  private List<ProductVariant> resolveSize(
      ParsedPriceRow row,
      String size,
      Collection<String> locationIds,
      String primaryLocationId,
      Map<String, Set<String>> explicitColors,
      ImportStats stats) {
    String shortcode = row.shortcode();
    // "The rest color": chỉ gán giá các variant ĐÃ CÓ chưa được màu-cụ-thể nào phủ; không tạo mới.
    if (row.isRestColor()) {
      return restColorVariants(shortcode, size, locationIds, explicitColors);
    }
    boolean allSize = isAllSize(size);
    List<ProductVariant> candidates =
        allSize
            ? variantRepository.findByProductShortcodeAndLocationIdIn(shortcode, locationIds)
            : variantRepository.findByProductShortcodeAndSizeNameAndLocationIdIn(
                shortcode, size, locationIds);
    List<ProductVariant> matched =
        row.isAllColor()
            ? candidates
            : candidates.stream().filter(v -> colorMatches(row.color(), v)).toList();
    if (!matched.isEmpty()) {
      return matched;
    }
    if (allSize) {
      return List.of();
    }

    // Chưa có variant cho (shortcode, size[, màu]) — xem shortcode đã tồn tại ở tag chưa.
    List<ProductVariant> existing =
        variantRepository.findByProductShortcodeAndLocationIdIn(shortcode, locationIds);
    if (!existing.isEmpty()) {
      return createForMissingSize(row, size, existing, stats);
    }
    // Nhánh 3: shortcode CHƯA có product/variant nào → KHÔNG tạo gì (tránh tự sinh product + SKU
    // đoán
    // bừa). Chỉ ghi nhận vào job (shortcode + tên + xưởng) để tạo thủ công sau qua chức năng
    // Update/sửa
    // sản phẩm. Dedupe theo shortcode ở ImportStats (nhiều dòng size không tạo nhiều mục).
    String name =
        row.product() != null && !row.product().isEmpty() ? row.product() : row.shortcode();
    stats.addPendingProduct(
        row.shortcode(),
        name,
        primaryLocationId,
        "shortcode chưa có — cần tạo product/variant thủ công");
    return List.of();
  }

  /** Variant của (shortcode, size) tại location, loại các màu đã được liệt kê tường minh. */
  private List<ProductVariant> restColorVariants(
      String shortcode,
      String size,
      Collection<String> locationIds,
      Map<String, Set<String>> explicitColors) {
    Set<String> excluded = explicitColors.getOrDefault(sizeKey(shortcode, size), Set.of());
    List<ProductVariant> baseVariants =
        isAllSize(size)
            ? variantRepository.findByProductShortcodeAndLocationIdIn(shortcode, locationIds)
            : variantRepository.findByProductShortcodeAndSizeNameAndLocationIdIn(
                shortcode, size, locationIds);
    return baseVariants.stream().filter(v -> !isExplicit(v, excluded)).toList();
  }

  // ----- Nhánh 2: shortcode đã có, thiếu size/màu → copy từ size đầy đủ nhất -----

  private List<ProductVariant> createForMissingSize(
      ParsedPriceRow row, String size, List<ProductVariant> existing, ImportStats stats) {
    ensureProduct(row, stats, "shortcode chưa có product — tạo mới");
    List<ProductVariant> created = new ArrayList<>();
    Map<String, List<ProductVariant>> byLocation =
        existing.stream().collect(Collectors.groupingBy(ProductVariant::getLocationId));
    for (Map.Entry<String, List<ProductVariant>> entry : byLocation.entrySet()) {
      String locationId = entry.getKey();
      List<ProductVariant> reference = fullestSizeVariants(entry.getValue());
      String refSize = reference.get(0).getSizeName();
      String reason = "thêm size '%s' (copy màu từ size '%s')".formatted(size, refSize);
      if (row.isAllColor()) {
        Set<String> done = new LinkedHashSet<>();
        for (ProductVariant ref : reference) {
          if (done.add(ref.getColorName())) {
            created.add(
                copyToSize(row, size, ref.getColorName(), locationId, ref, refSize, reason, stats));
          }
        }
      } else {
        ProductVariant ref =
            reference.stream()
                .filter(v -> row.color().equals(v.getColorName()))
                .findFirst()
                .orElse(reference.get(0));
        created.add(copyToSize(row, size, row.color(), locationId, ref, refSize, reason, stats));
      }
    }
    return created;
  }

  /** Nhóm variant theo size, trả về nhóm size có nhiều màu nhất (đầy đủ nhất). */
  private static List<ProductVariant> fullestSizeVariants(List<ProductVariant> variants) {
    return variants.stream()
        .collect(Collectors.groupingBy(ProductVariant::getSizeName))
        .values()
        .stream()
        .max(java.util.Comparator.comparingInt(VariantResolver::distinctColorCount))
        .orElseThrow();
  }

  private static int distinctColorCount(List<ProductVariant> variants) {
    return (int) variants.stream().map(ProductVariant::getColorName).distinct().count();
  }

  private ProductVariant copyToSize(
      ParsedPriceRow row,
      String size,
      String color,
      String locationId,
      ProductVariant reference,
      String refSize,
      String reason,
      ImportStats stats) {
    String sku = swapSizeInSku(reference.getSku(), refSize, size);
    return persistVariant(
        row.shortcode(), size, color, locationId, sku, row.rowNumber(), reason, stats);
  }

  // ----- Chung -----

  private ProductVariant persistVariant(
      String shortcode,
      String size,
      String color,
      String locationId,
      String sku,
      int rowNumber,
      String reason,
      ImportStats stats) {
    // Idempotent: (sku, location) là UNIQUE → đã tồn tại (re-import / màu lặp ở nhiều dòng) thì
    // dùng lại.
    ProductVariant existing =
        variantRepository.findBySkuAndLocationId(sku, locationId).orElse(null);
    if (existing != null) {
      return existing;
    }
    String safeColor =
        color == null || color.length() <= ID_MAX ? color : color.substring(0, ID_MAX);
    ProductVariant variant =
        ProductVariant.builder()
            .id(newVariantId())
            .productShortcode(shortcode)
            .locationId(locationId)
            .sku(sku)
            .sizeName(size)
            .colorName(safeColor)
            .active(true)
            .build();
    variantRepository.save(variant);
    stats.addCreatedVariant(
        shortcode, size, color, locationId, sku, variant.getId(), rowNumber, reason);
    log.info(
        "Tạo variant {} (shortcode={} size={} color={} location={}): {}",
        variant.getId(),
        shortcode,
        size,
        color,
        locationId,
        reason);
    return variant;
  }

  private void ensureProduct(ParsedPriceRow row, ImportStats stats, String reason) {
    if (!productRepository.findByShortcode(row.shortcode()).isEmpty()) {
      return;
    }
    Product product =
        Product.builder()
            .id(newGeneratedId())
            .shortcode(row.shortcode())
            .name(
                row.product() != null && !row.product().isEmpty() ? row.product() : row.shortcode())
            .category(row.category())
            .active(true)
            .build();
    productRepository.save(product);
    stats.addCreatedProduct(row.shortcode(), product.getName(), reason);
    log.info("Tạo product shortcode={} name={}", row.shortcode(), product.getName());
  }

  private static String newVariantId() {
    return newGeneratedId();
  }

  /** id surrogate cho record tạo lúc import (product/variant chưa có S_ID gốc): prefix 'GEN-'. */
  private static String newGeneratedId() {
    String id = "GEN-" + UUID.randomUUID().toString().replace("-", "");
    return id.length() > ID_MAX ? id.substring(0, ID_MAX) : id;
  }

  /** Đổi phần size cuối sku: "USTNL3600-Black-L" + (L→XS) → "USTNL3600-Black-XS". */
  static String swapSizeInSku(String refSku, String refSize, String newSize) {
    String suffix = "-" + refSize;
    String base =
        refSku.endsWith(suffix) ? refSku.substring(0, refSku.length() - suffix.length()) : refSku;
    String sku = base + "-" + newSize.replace(" ", "");
    return sku.length() > ID_MAX ? sku.substring(0, ID_MAX) : sku;
  }

  // ----- Khớp màu (SKU là chính, colorName là phụ) -----

  /** Variant khớp màu file nếu trùng token màu trong SKU HOẶC trùng colorName (sau chuẩn hoá). */
  private static boolean colorMatches(String fileColor, ProductVariant variant) {
    String want = normalizeColor(fileColor);
    if (want.isEmpty()) {
      return false;
    }
    return want.equals(skuColorSegment(variant.getSku()))
        || want.equals(normalizeColor(variant.getColorName()));
  }

  private static boolean isExplicit(ProductVariant variant, Set<String> excludedColors) {
    return excludedColors.contains(skuColorSegment(variant.getSku()))
        || excludedColors.contains(normalizeColor(variant.getColorName()));
  }

  /**
   * Token màu = đoạn giữa dấu '-' đầu và cuối của SKU ({@code prefix-Color-size}); đã chuẩn hoá.
   */
  static String skuColorSegment(String sku) {
    if (sku == null) {
      return "";
    }
    int first = sku.indexOf('-');
    int last = sku.lastIndexOf('-');
    if (first < 0 || last <= first) {
      return "";
    }
    return normalizeColor(sku.substring(first + 1, last));
  }

  /** Chuẩn hoá tên màu để so khớp: lowercase + bỏ mọi ký tự không phải [a-z0-9]. */
  static String normalizeColor(String s) {
    return s == null ? "" : NON_ALNUM.matcher(s.toLowerCase(Locale.ROOT)).replaceAll("");
  }

  private static boolean isAllSize(String size) {
    if (size == null) {
      return false;
    }
    String s = size.trim();
    return s.equalsIgnoreCase("All size") || s.equalsIgnoreCase("All sizes");
  }

  private static String sizeKey(String shortcode, String size) {
    return shortcode + "|" + size;
  }
}
