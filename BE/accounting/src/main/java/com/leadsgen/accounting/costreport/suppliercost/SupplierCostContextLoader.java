package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierImportTaxLookup;
import com.leadsgen.accounting.costreport.calc.SupplierImportTaxRate;
import com.leadsgen.accounting.location.LocationRepository;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.CountryCodeResolver;
import com.leadsgen.accounting.pricing.ShippingZoneResolver;
import com.leadsgen.accounting.pricing.supplier.SupplierPriceLoader;
import com.leadsgen.accounting.pricing.supplier.ship.SupplierShipWeightLoader;
import com.leadsgen.accounting.product.ProductRepository;
import com.leadsgen.accounting.product.ProductVariantRepository;
import com.leadsgen.accounting.product.domain.ProductVariant;
import com.leadsgen.accounting.reconciliation.FactorySupResolver;
import com.leadsgen.accounting.tax.eu.EuTaxRateRepository;
import com.leadsgen.accounting.tax.eu.domain.EuTaxRate;
import com.leadsgen.accounting.tax.importtax.VariantImportTaxRepository;
import com.leadsgen.accounting.tax.importtax.calc.ImportTaxWindowPicker;
import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import com.leadsgen.accounting.tax.vat.VatExemptSellerRepository;
import com.leadsgen.accounting.tax.vat.domain.VatExemptSeller;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nạp 1 lần mọi thứ cần để tính giá vốn của một lần đối soát: variant theo SKU, giá trả sup của đợt
 * hiệu lực, zone ship, thuế suất EU/UK, seller miễn VAT, location (EU/UK + tag xưởng) và thuế nhập
 * khẩu.
 *
 * <p>Giá trả sup nạp CẢ CÁC ĐỢT: mỗi dòng tự chọn đợt hiệu lực theo payment_date của đơn mình —
 * giống hệt cách đối soát doanh thu chọn cửa sổ giá xưởng.
 */
@Component
@RequiredArgsConstructor
public class SupplierCostContextLoader {

  private final ProductVariantRepository variantRepository;
  private final SupplierPriceLoader priceLoader;
  private final SupplierShipWeightLoader shipWeightLoader;
  private final ShippingZoneResolver zoneResolver;
  private final CountryCodeResolver countryCodeResolver;
  private final EuTaxRateRepository euTaxRateRepository;
  private final VatExemptSellerRepository vatExemptSellerRepository;
  private final LocationRepository locationRepository;
  private final VariantImportTaxRepository importTaxRepository;
  private final FactorySupResolver factorySupResolver;
  private final ProductRepository productRepository;

  /**
   * @param skus mọi SKU + FF-SKU xuất hiện trong file Sale report
   */
  @Transactional(readOnly = true)
  public SupplierCostContext load(Collection<String> skus) {
    return load(skus, null);
  }

  /**
   * Như {@link #load(Collection)} nhưng GHIM giá trả sup vào đúng đợt {@code pinnedWindow} (null =
   * suy đợt theo ngày giá của từng dòng như thường).
   *
   * <p>Dùng cho "đối soát lại theo bảng giá ngày …": chỉ bảng GIÁ TRẢ SUP bị ghim; bậc cân ship và
   * thuế nhập khẩu vẫn theo ngày giá vì chúng là bảng khác, có cửa sổ riêng.
   *
   * @param pinnedWindow {@code apply_from} của đợt giá được chọn
   */
  @Transactional(readOnly = true)
  public SupplierCostContext load(Collection<String> skus, LocalDateTime pinnedWindow) {
    Map<String, ProductVariant> variantBySku = loadVariants(skus);
    List<String> variantIds =
        variantBySku.values().stream().map(ProductVariant::getId).distinct().toList();
    Map<String, Location> locations = loadLocations();
    SupplierCostPriceLookup prices =
        new SupplierCostPriceLookup(
            priceLoader.loadAllWindows(variantIds),
            shipWeightLoader.loadAll(),
            zoneResolver,
            countryCodeResolver,
            sharedTagLocationIds(locations));
    if (pinnedWindow != null) {
      prices.pinWindow(pinnedWindow);
    }
    return new SupplierCostContext(
        variantBySku,
        prices,
        loadImportTax(),
        loadEuTaxRates(),
        loadExemptSellers(),
        locations,
        loadPartnerNames(locations),
        loadProductNames(variantBySku));
  }

  /**
   * shortcode → TÊN sản phẩm, cho xưởng phân nhóm giá ship theo tên (Hatta: tên có "Mug" thì ăn giá
   * ship nhóm mug). Chỉ nạp shortcode của các variant đã resolve nên tập rất nhỏ.
   */
  private Map<String, String> loadProductNames(Map<String, ProductVariant> variantBySku) {
    List<String> shortcodes =
        variantBySku.values().stream()
            .map(ProductVariant::getProductShortcode)
            .filter(s -> s != null && !s.isBlank())
            .distinct()
            .toList();
    if (shortcodes.isEmpty()) {
      return Map.of();
    }
    Map<String, String> out = new HashMap<>();
    productRepository
        .findByShortcodeIn(shortcodes)
        .forEach(p -> out.put(p.getShortcode(), p.getName()));
    return out;
  }

  /**
   * locationId → tên xưởng ĐÃ GOM nhóm, dùng chung {@link FactorySupResolver} với Check detail và
   * báo cáo nhóm xưởng (TSC + TSC TTS → TSC; tag Grand → MadEngine). Nhờ vậy cột Partner của giá
   * vốn tự tính suy từ SKU của đơn chứ không phụ thuộc cột Partner của file xưởng, và gom cùng một
   * kiểu với các báo cáo khác.
   */
  private Map<String, String> loadPartnerNames(Map<String, Location> locations) {
    FactorySupResolver.Resolver resolver = factorySupResolver.snapshot();
    Map<String, String> out = new HashMap<>();
    locations.forEach(
        (id, loc) -> {
          String grouped = resolver.resolve(loc.getName());
          if (grouped != null && !grouped.isBlank()) {
            out.put(id, grouped);
          }
        });
    return out;
  }

  /** Khoá {@code sku|locationId} (ưu tiên) + {@code sku} — đúng luật resolve của doanh thu. */
  private Map<String, ProductVariant> loadVariants(Collection<String> skus) {
    List<String> clean = skus.stream().filter(s -> s != null && !s.isBlank()).distinct().toList();
    Map<String, ProductVariant> bySku = new HashMap<>();
    if (clean.isEmpty()) {
      return bySku;
    }
    for (ProductVariant v : variantRepository.findBySkuIn(clean)) {
      String loc = v.getLocationId() != null ? v.getLocationId() : "";
      bySku.put(v.getSku() + "|" + loc, v);
      bySku.putIfAbsent(v.getSku(), v);
    }
    return bySku;
  }

  private Map<String, BigDecimal> loadEuTaxRates() {
    return euTaxRateRepository.findAll().stream()
        .collect(Collectors.toMap(EuTaxRate::getCode, EuTaxRate::getRate));
  }

  /**
   * Seller được duyệt miễn VAT — lấy {@code user_id} (mã seller, vd "A26261") vì tập này đem so với
   * cột SELLER_ID của Sale report.
   *
   * <p>KHÔNG dùng {@code getId()}: đó là {@code s_id} — id nội bộ của hệ thống nguồn (vd
   * "Ue8tuBK2f2ls7Wb4"), không bao giờ khớp mã seller nên miễn VAT sẽ không có tác dụng.
   */
  private Set<String> loadExemptSellers() {
    return vatExemptSellerRepository.findByState("approved").stream()
        .map(VatExemptSeller::getUserId)
        .filter(id -> id != null && !id.isBlank())
        .collect(Collectors.toSet());
  }

  private Map<String, Location> loadLocations() {
    return locationRepository.findAll().stream()
        .collect(Collectors.toMap(Location::getId, Function.identity()));
  }

  /**
   * Location thuộc tag mà NHIỀU location cùng dùng (tag {@code China} = Champy, EffiPrint, Xufa,
   * Tayna, TianLong; tag {@code Sierra} = Snapfox + 240Express…).
   *
   * <p>Chỉ những location này mới cần nhánh "suy zone từ giá của variant" ở {@link
   * SupplierCostPriceLookup}: bản đồ zone lưu theo TAG nên xưởng import sau ghi đè bản đồ của xưởng
   * trước. Tag của riêng một xưởng thì bản đồ và giá luôn đến từ cùng một file, không bao giờ lệch
   * — cho qua nhánh đó là mở rủi ro không cần thiết.
   */
  private static Set<String> sharedTagLocationIds(Map<String, Location> locations) {
    Map<String, Long> countByTag =
        locations.values().stream()
            .map(Location::getTag)
            .filter(tag -> tag != null && !tag.isBlank())
            .collect(Collectors.groupingBy(tag -> tag, Collectors.counting()));
    return locations.values().stream()
        .filter(loc -> countByTag.getOrDefault(loc.getTag(), 0L) > 1)
        .map(Location::getId)
        .collect(Collectors.toSet());
  }

  /**
   * Thuế nhập khẩu: nạp mọi cửa sổ đang hoạt động, gom theo variant; cửa sổ thắng chốt theo ngày
   * thanh toán của từng dòng (dùng chung {@link ImportTaxWindowPicker} với đối soát doanh thu).
   */
  private SupplierImportTaxLookup loadImportTax() {
    Map<String, List<VariantImportTax>> byVariant = new HashMap<>();
    for (VariantImportTax row : importTaxRepository.findByDeletedFalse()) {
      byVariant.computeIfAbsent(row.getVariantId(), k -> new ArrayList<>()).add(row);
    }
    return (variantId, at, shipToEu) -> {
      VariantImportTax win = ImportTaxWindowPicker.pick(byVariant.get(variantId), at);
      if (win == null) {
        return null;
      }
      BigDecimal rate = shipToEu ? win.getTaxEu() : win.getTaxUs();
      return rate == null ? null : new SupplierImportTaxRate(rate, win.getCalcType());
    };
  }
}
