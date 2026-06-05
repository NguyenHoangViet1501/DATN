package com.leadsgen.accounting.product;

import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.VariantAddonFeeRepository;
import com.leadsgen.accounting.pricing.VariantShippingPriceRepository;
import com.leadsgen.accounting.pricing.VariantSideFeeRepository;
import com.leadsgen.accounting.pricing.VariantTierPriceRepository;
import com.leadsgen.accounting.pricing.MethodZoneView;
import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.product.domain.Product;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.product.dto.AmountPair;
import com.leadsgen.accounting.product.dto.CatalogColumns;
import com.leadsgen.accounting.product.dto.PricedCells;
import com.leadsgen.accounting.product.dto.ProductCatalogPageResponse;
import com.leadsgen.accounting.product.dto.ProductGroupResponse;
import com.leadsgen.accounting.product.dto.ProductRowResponse;
import java.math.BigDecimal;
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

@Service
@RequiredArgsConstructor
public class ProductCatalogServiceImpl implements ProductCatalogService {

  private static final List<String> SIZE_ORDER =
      List.of("XS", "S", "M", "L", "XL", "2XL", "3XL", "4XL", "5XL");
  // Cấu trúc cột chuẩn (theo file giá Matterhorn); loại nào DB có thêm thì nối sau, alpha.
  private static final List<String> TIER_ALL =
      List.of("STARTER", "BRONZE", "SILVER", "GOLD", "PLATINUM", "DIAMOND");
  private static final List<String> SIDE_ORDER =
      List.of(
          "FRONT_BACK",
          "SLEEVE",
          "INSIDE_NECK_LABEL_ITEM",
          "ON_DEMAND_INSERT_PACK",
          "CUSTOM_PACKAGING_SLIP_PACK");
  private static final List<String> ADDON_ORDER =
      List.of("PRIORITY", "ORDER_WITH_LABEL", "PROACTIVE_TRACKING");
  private static final List<String> METHOD_ORDER =
      List.of("ECONOMY", "STANDARD", "EXPRESS", "PRIORITY_EXPRESS");

  private final ProductRepository productRepository;
  private final ProductVariantRepository variantRepository;
  private final LocationRepository locationRepository;
  private final VariantTierPriceRepository tierRepository;
  private final VariantSideFeeRepository sideFeeRepository;
  private final VariantAddonFeeRepository addonRepository;
  private final VariantShippingPriceRepository shippingRepository;

  @Override
  @Transactional(readOnly = true)
  public ProductCatalogPageResponse listCatalog(int page, int size, String q, String tag) {
    String query = (q == null || q.isBlank()) ? null : q.trim();
    Pageable pageable = PageRequest.of(page, size, Sort.by("category", "name", "shortcode"));

    List<String> tagLocationIds = List.of();
    Page<Product> productPage;
    if (tag != null && !tag.isBlank()) {
      tagLocationIds =
          locationRepository.findByTag(tag.trim()).stream().map(Location::getId).toList();
      List<String> tagShortcodes =
          tagLocationIds.isEmpty()
              ? List.of()
              : variantRepository.findDistinctShortcodesByLocationIdIn(tagLocationIds);
      productPage =
          tagShortcodes.isEmpty()
              ? Page.empty(pageable)
              : productRepository.searchInShortcodes(query, tagShortcodes, pageable);
    } else {
      productPage = productRepository.search(query, pageable);
    }

    List<Product> products = productPage.getContent();
    List<String> shortcodes = products.stream().map(Product::getShortcode).toList();
    List<ProductVariant> variants;
    if (shortcodes.isEmpty()) {
      variants = List.of();
    } else if (!tagLocationIds.isEmpty()) {
      // Lọc tag → chỉ lấy variant ở location của tag đó (dòng summary đúng phạm vi tag).
      variants =
          variantRepository.findByProductShortcodeInAndLocationIdIn(shortcodes, tagLocationIds);
    } else {
      variants = variantRepository.findByProductShortcodeIn(shortcodes);
    }

    PriceMaps prices = loadPrices(variants);
    Map<String, String> locNames = loadLocationNames(variants);
    Map<String, List<ProductVariant>> byShortcode =
        variants.stream().collect(Collectors.groupingBy(ProductVariant::getProductShortcode));

    List<ProductGroupResponse> items =
        products.stream()
            .map(
                p ->
                    summaryGroup(
                        p, byShortcode.getOrDefault(p.getShortcode(), List.of()), prices, locNames))
            .toList();
    return new ProductCatalogPageResponse(
        items,
        buildColumns(),
        productPage.getNumber(),
        productPage.getSize(),
        productPage.getTotalElements(),
        productPage.getTotalPages());
  }

  /** Bộ cột cố định toàn cục: union mọi loại đang có trong DB, sắp theo cấu trúc chuẩn. */
  private CatalogColumns buildColumns() {
    List<String> sideFees = orderByPreferred(sideFeeRepository.findDistinctFeeTypes(), SIDE_ORDER);
    List<String> addons =
        orderByPreferred(
            addonRepository.findDistinctAddonTypes().stream().map(AddonType::name).toList(),
            ADDON_ORDER);
    List<String> shipping =
        shippingRepository.findDistinctMethodZones().stream()
            .map(mz -> mz.getMethod().name() + "_" + mz.getZone())
            .sorted(ProductCatalogServiceImpl::compareShipping)
            .toList();
    return new CatalogColumns(TIER_ALL, sideFees, addons, shipping);
  }

  /** Sắp theo thứ tự ưu tiên (preferred trước, còn lại theo alpha). */
  private static List<String> orderByPreferred(List<String> values, List<String> preferred) {
    return values.stream()
        .sorted(
            Comparator.comparingInt((String v) -> rankIn(preferred, v)).thenComparing(v -> v))
        .toList();
  }

  private static int compareShipping(String a, String b) {
    String[] pa = splitMethodZone(a);
    String[] pb = splitMethodZone(b);
    int mi = rankIn(METHOD_ORDER, pa[0]) - rankIn(METHOD_ORDER, pb[0]);
    return mi != 0 ? mi : pa[1].compareTo(pb[1]);
  }

  private static String[] splitMethodZone(String key) {
    for (String m : METHOD_ORDER) {
      if (key.startsWith(m + "_")) {
        return new String[] {m, key.substring(m.length() + 1)};
      }
    }
    int i = key.indexOf('_');
    return i < 0 ? new String[] {key, ""} : new String[] {key.substring(0, i), key.substring(i + 1)};
  }

  private static int rankIn(List<String> order, String value) {
    int i = order.indexOf(value);
    return i >= 0 ? i : order.size() + 1;
  }

  @Override
  @Transactional(readOnly = true)
  public List<ProductRowResponse> variantsForRow(String shortcode, String size, String locationId) {
    List<ProductVariant> variants =
        variantRepository.findByProductShortcodeAndSizeNameAndLocationId(
            shortcode, size, locationId);
    PriceMaps prices = loadPrices(variants);
    Map<String, String> locNames = loadLocationNames(variants);
    return variants.stream()
        .sorted(
            Comparator.comparing((ProductVariant v) -> nullSafe(v.getColorName()))
                .thenComparing(v -> nullSafe(v.getSku())))
        .map(
            v ->
                new ProductRowResponse(
                    v.getSizeName(),
                    colorLabel(v.getColorName()),
                    locName(locNames, v),
                    v.getLocationId(),
                    v.getSku(),
                    cellsFor(v.getId(), prices)))
        .toList();
  }

  /** Dòng summary: gom variant theo (size, location), lấy variant đại diện, color = "All color". */
  private ProductGroupResponse summaryGroup(
      Product product, List<ProductVariant> variants, PriceMaps prices, Map<String, String> locNames) {
    Map<String, ProductVariant> representative = new LinkedHashMap<>();
    variants.stream()
        .sorted(
            Comparator.comparingInt((ProductVariant v) -> sizeRank(v.getSizeName()))
                .thenComparing(v -> locName(locNames, v)))
        .forEach(v -> representative.putIfAbsent(v.getSizeName() + "|" + v.getLocationId(), v));

    List<ProductRowResponse> rows =
        representative.values().stream()
            .map(
                v ->
                    new ProductRowResponse(
                        v.getSizeName(),
                        "All color",
                        locName(locNames, v),
                        v.getLocationId(),
                        null,
                        cellsFor(v.getId(), prices)))
            .toList();
    return new ProductGroupResponse(
        product.getShortcode(), product.getName(), product.getCategory(), rows);
  }

  private PriceMaps loadPrices(List<ProductVariant> variants) {
    List<String> ids = variants.stream().map(ProductVariant::getId).toList();
    if (ids.isEmpty()) {
      return PriceMaps.empty();
    }
    Map<String, Map<String, BigDecimal>> tiers = new HashMap<>();
    tierRepository
        .findByVariantIdIn(ids)
        .forEach(
            t ->
                tiers
                    .computeIfAbsent(t.getVariantId(), k -> new LinkedHashMap<>())
                    .put(t.getTierCode().name(), t.getPrice()));
    Map<String, Map<String, BigDecimal>> sideFees = new HashMap<>();
    sideFeeRepository
        .findByVariantIdIn(ids)
        .forEach(
            s ->
                sideFees
                    .computeIfAbsent(s.getVariantId(), k -> new LinkedHashMap<>())
                    .put(s.getFeeType(), s.getAmount()));
    Map<String, Map<String, AmountPair>> addons = new HashMap<>();
    addonRepository
        .findByVariantIdIn(ids)
        .forEach(
            a ->
                addons
                    .computeIfAbsent(a.getVariantId(), k -> new LinkedHashMap<>())
                    .put(a.getAddonType().name(), new AmountPair(a.getFirstAmount(), a.getAddingAmount())));
    Map<String, Map<String, AmountPair>> shipping = new HashMap<>();
    shippingRepository
        .findByVariantIdIn(ids)
        .forEach(
            sp ->
                shipping
                    .computeIfAbsent(sp.getVariantId(), k -> new LinkedHashMap<>())
                    .put(
                        sp.getMethod().name() + "_" + sp.getZone(),
                        new AmountPair(sp.getFirstAmount(), sp.getAddingAmount())));
    return new PriceMaps(tiers, sideFees, addons, shipping);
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

  private static PricedCells cellsFor(String variantId, PriceMaps p) {
    return new PricedCells(
        p.tiers().getOrDefault(variantId, Map.of()),
        p.sideFees().getOrDefault(variantId, Map.of()),
        p.addons().getOrDefault(variantId, Map.of()),
        p.shipping().getOrDefault(variantId, Map.of()));
  }

  private static String locName(Map<String, String> locNames, ProductVariant v) {
    return locNames.getOrDefault(v.getLocationId(), nullSafe(v.getLocationId()));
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

  /** Giá batch theo variantId (4 bảng) để dựng PricedCells nhanh, tránh N+1. */
  private record PriceMaps(
      Map<String, Map<String, BigDecimal>> tiers,
      Map<String, Map<String, BigDecimal>> sideFees,
      Map<String, Map<String, AmountPair>> addons,
      Map<String, Map<String, AmountPair>> shipping) {
    static PriceMaps empty() {
      return new PriceMaps(Map.of(), Map.of(), Map.of(), Map.of());
    }
  }
}
