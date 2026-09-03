package com.leadsgen.accounting.pricing.supplier;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.supplier.SupplierPriceLoader.SupplierPriceMaps;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierCatalogColumns;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierCatalogPageResponse;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierGroupResponse;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierRowResponse;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dựng bảng giá trả sup theo trang: lấy product ĐANG có giá trả sup (lọc thêm theo xưởng / từ
 * khoá), gom dòng summary theo (size, location) rồi gắn giá của đợt hiệu lực ở ngày xem.
 */
@Service
@RequiredArgsConstructor
public class SupplierPriceCatalogServiceImpl implements SupplierPriceCatalogService {

  private static final String NO_MATCH = " __none__"; // sentinel: không khớp shortcode nào
  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final List<String> SIZE_ORDER =
      List.of("XS", "S", "M", "L", "XL", "2XL", "3XL", "4XL", "5XL");
  private static final List<String> PRINT_ORDER =
      List.of("FRONT_PRINT", "BACK_PRINT", "SLEEVE_PRINT", "INSIDE_NECK_LABEL");
  private static final List<String> ADDON_ORDER =
      List.of(
          "PRIORITY",
          "ORDER_WITH_LABEL",
          "PROACTIVE_TRACKING",
          "PACKING_SLIP",
          "GIFT_MESSAGE",
          "STICKER_2X2",
          "STICKER_3X3",
          "STICKER_3X4",
          "ON_DEMAND_INSERT_PACK");
  private static final List<String> METHOD_ORDER =
      List.of("ECONOMY", "STANDARD", "EXPRESS", "PRIORITY_EXPRESS");

  private final ProductRepository productRepository;
  private final ProductVariantRepository variantRepository;
  private final LocationRepository locationRepository;
  private final SupplierPriceSheetRepository sheetRepository;
  private final SupplierPrintFeeRepository printFeeRepository;
  private final SupplierAddonFeeRepository addonRepository;
  private final SupplierPriceLoader priceLoader;

  @Override
  @Transactional(readOnly = true)
  public SupplierCatalogPageResponse listCatalog(
      int page, int size, String q, String tag, LocalDate date) {
    String query = (q == null || q.isBlank()) ? null : q.trim();
    Pageable pageable = PageRequest.of(page, size, Sort.by("category", "name", "shortcode"));

    List<String> tagLocationIds = locationIdsOfTag(tag);
    // Chỉ product ĐANG có giá trả sup; lọc xưởng thì giao thêm với product có variant ở xưởng đó.
    List<String> restrict = sheetRepository.findDistinctShortcodes();
    if (!tagLocationIds.isEmpty()) {
      restrict =
          intersect(
              restrict, variantRepository.findDistinctShortcodesByLocationIdIn(tagLocationIds));
    } else if (tag != null && !tag.isBlank()) {
      restrict = List.of(); // tag không có location nào → không có gì để hiện
    }
    if (restrict.isEmpty()) {
      return emptyPage(page, size);
    }

    Page<Product> productPage =
        productRepository.searchInShortcodes(
            query, restrict, skuShortcodes(query, tagLocationIds), pageable);
    List<Product> products = productPage.getContent();
    List<ProductVariant> variants = pricedVariants(products, tagLocationIds);
    SupplierPriceMaps prices =
        priceLoader.load(variants.stream().map(ProductVariant::getId).toList(), viewAt(date));
    Map<String, String> locationNames = loadLocationNames(variants);
    Map<String, List<ProductVariant>> byShortcode =
        variants.stream().collect(Collectors.groupingBy(ProductVariant::getProductShortcode));

    List<SupplierGroupResponse> items =
        products.stream()
            .map(
                p ->
                    summaryGroup(
                        p,
                        byShortcode.getOrDefault(p.getShortcode(), List.of()),
                        prices,
                        locationNames,
                        query))
            .filter(group -> !group.rows().isEmpty())
            .toList();
    return new SupplierCatalogPageResponse(
        items,
        buildColumns(prices),
        productPage.getNumber(),
        productPage.getSize(),
        productPage.getTotalElements(),
        productPage.getTotalPages());
  }

  @Override
  @Transactional(readOnly = true)
  public List<SupplierRowResponse> variantsForRow(
      String shortcode, String size, String locationId, LocalDate date) {
    List<ProductVariant> variants =
        onlyPriced(
            variantRepository.findByProductShortcodeAndSizeNameAndLocationId(
                shortcode, size, locationId));
    SupplierPriceMaps prices =
        priceLoader.load(variants.stream().map(ProductVariant::getId).toList(), viewAt(date));
    Map<String, String> locationNames = loadLocationNames(variants);
    return variants.stream()
        .sorted(
            Comparator.comparing((ProductVariant v) -> nullSafe(v.getColorName()))
                .thenComparing(v -> nullSafe(v.getSku())))
        .map(v -> row(v, colorLabel(v.getColorName()), v.getSku(), prices, locationNames))
        .toList();
  }

  // ----- Dựng dòng -----

  /** Dòng summary: gom variant theo (size, location), lấy variant đại diện, color = "All color". */
  private SupplierGroupResponse summaryGroup(
      Product product,
      List<ProductVariant> variants,
      SupplierPriceMaps prices,
      Map<String, String> locationNames,
      String query) {
    boolean nameMatched =
        query == null
            || containsIc(product.getName(), query)
            || containsIc(product.getShortcode(), query);
    List<ProductVariant> use =
        nameMatched
            ? variants
            : variants.stream().filter(v -> containsIc(v.getSku(), query)).toList();

    Map<String, ProductVariant> representative = new LinkedHashMap<>();
    use.stream()
        .sorted(
            Comparator.comparingInt((ProductVariant v) -> sizeRank(v.getSizeName()))
                .thenComparing(v -> locationName(locationNames, v)))
        .forEach(v -> representative.putIfAbsent(v.getSizeName() + "|" + v.getLocationId(), v));

    List<SupplierRowResponse> rows =
        representative.values().stream()
            .map(v -> row(v, "All color", null, prices, locationNames))
            .toList();
    return new SupplierGroupResponse(
        product.getShortcode(), product.getName(), product.getCategory(), rows);
  }

  private static SupplierRowResponse row(
      ProductVariant variant,
      String color,
      String sku,
      SupplierPriceMaps prices,
      Map<String, String> locationNames) {
    LocalDate[] window = prices.window().get(variant.getId());
    return new SupplierRowResponse(
        variant.getSizeName(),
        color,
        locationName(locationNames, variant),
        variant.getLocationId(),
        sku,
        prices.cellsFor(variant.getId()),
        window == null ? null : window[0],
        window == null ? null : window[1]);
  }

  /**
   * Bộ cột: phí mặt in + dịch vụ thêm lấy union toàn DB (cấu trúc bảng ổn định giữa các trang); cột
   * ship chỉ gồm method-zone CÓ giá trong tập đang xem (lọc 1 xưởng chỉ thấy zone xưởng đó dùng).
   */
  private SupplierCatalogColumns buildColumns(SupplierPriceMaps prices) {
    List<String> shipping =
        prices.cells().values().stream()
            .flatMap(c -> c.shipping().keySet().stream())
            .distinct()
            .sorted(SupplierPriceCatalogServiceImpl::compareShipping)
            .toList();
    return new SupplierCatalogColumns(
        orderByPreferred(printFeeRepository.findDistinctFeeTypes(), PRINT_ORDER),
        orderByPreferred(addonRepository.findDistinctAddonTypes(), ADDON_ORDER),
        shipping);
  }

  // ----- Lọc variant / location -----

  private List<String> locationIdsOfTag(String tag) {
    if (tag == null || tag.isBlank()) {
      return List.of();
    }
    return locationRepository.findByTag(tag.trim()).stream().map(Location::getId).toList();
  }

  /** Shortcode khớp theo SKU (tìm kiếm); sentinel khi không tìm kiếm / không khớp. */
  private List<String> skuShortcodes(String query, List<String> tagLocationIds) {
    if (query == null) {
      return List.of(NO_MATCH);
    }
    List<String> found =
        tagLocationIds.isEmpty()
            ? variantRepository.findDistinctShortcodesBySkuLike(query)
            : variantRepository.findDistinctShortcodesBySkuLikeAndLocationIdIn(
                query, tagLocationIds);
    return found.isEmpty() ? List.of(NO_MATCH) : found;
  }

  private List<ProductVariant> pricedVariants(List<Product> products, List<String> tagLocationIds) {
    List<String> shortcodes = products.stream().map(Product::getShortcode).toList();
    if (shortcodes.isEmpty()) {
      return List.of();
    }
    List<ProductVariant> variants =
        tagLocationIds.isEmpty()
            ? variantRepository.findByProductShortcodeIn(shortcodes)
            : variantRepository.findByProductShortcodeInAndLocationIdIn(shortcodes, tagLocationIds);
    return onlyPriced(variants);
  }

  /** Bỏ variant chưa có giá trả sup để không hiện dòng trống. */
  private List<ProductVariant> onlyPriced(List<ProductVariant> variants) {
    if (variants.isEmpty()) {
      return variants;
    }
    Set<String> priced =
        Set.copyOf(
            sheetRepository.findPricedVariantIds(
                variants.stream().map(ProductVariant::getId).toList()));
    return variants.stream().filter(v -> priced.contains(v.getId())).toList();
  }

  private Map<String, String> loadLocationNames(List<ProductVariant> variants) {
    Set<String> ids =
        variants.stream()
            .map(ProductVariant::getLocationId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    if (ids.isEmpty()) {
      return Map.of();
    }
    Map<String, String> names = new HashMap<>();
    locationRepository.findAllById(ids).forEach(l -> names.put(l.getId(), l.getName()));
    return names;
  }

  // ----- Helpers -----

  private static LocalDateTime viewAt(LocalDate date) {
    return (date == null ? LocalDate.now(VN_ZONE) : date).atStartOfDay();
  }

  private static SupplierCatalogPageResponse emptyPage(int page, int size) {
    return new SupplierCatalogPageResponse(
        List.of(), new SupplierCatalogColumns(List.of(), List.of(), List.of()), page, size, 0, 0);
  }

  private static List<String> intersect(List<String> a, List<String> b) {
    Set<String> set = Set.copyOf(b);
    return a.stream().filter(set::contains).toList();
  }

  private static List<String> orderByPreferred(List<String> values, List<String> preferred) {
    return values.stream()
        .sorted(Comparator.comparingInt((String v) -> rankIn(preferred, v)).thenComparing(v -> v))
        .toList();
  }

  private static int compareShipping(String a, String b) {
    String[] pa = splitMethodZone(a);
    String[] pb = splitMethodZone(b);
    int byMethod = rankIn(METHOD_ORDER, pa[0]) - rankIn(METHOD_ORDER, pb[0]);
    return byMethod != 0 ? byMethod : pa[1].compareTo(pb[1]);
  }

  private static String[] splitMethodZone(String key) {
    for (String method : METHOD_ORDER) {
      if (key.startsWith(method + "_")) {
        return new String[] {method, key.substring(method.length() + 1)};
      }
    }
    int i = key.indexOf('_');
    return i < 0
        ? new String[] {key, ""}
        : new String[] {key.substring(0, i), key.substring(i + 1)};
  }

  private static int rankIn(List<String> order, String value) {
    int i = order.indexOf(value);
    return i >= 0 ? i : order.size() + 1;
  }

  private static String locationName(Map<String, String> names, ProductVariant variant) {
    return names.getOrDefault(variant.getLocationId(), nullSafe(variant.getLocationId()));
  }

  private static String colorLabel(String color) {
    return nullSafe(color).isEmpty() ? "All color" : color;
  }

  private static int sizeRank(String size) {
    if (size == null) {
      return 999;
    }
    int i = SIZE_ORDER.indexOf(size.trim().toUpperCase(Locale.ROOT));
    return i >= 0 ? i : 500;
  }

  private static String nullSafe(String s) {
    return s == null ? "" : s;
  }

  private static boolean containsIc(String value, String q) {
    return value != null
        && q != null
        && value.toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT));
  }
}
