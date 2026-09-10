package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.calc.SupplierPriceLookup;
import com.leadsgen.accounting.pricing.CountryCodeResolver;
import com.leadsgen.accounting.pricing.ShippingZoneResolver;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.supplier.SupplierPriceLoader.SupplierPriceWindows;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierPriceCells;
import com.leadsgen.accounting.product.dto.AmountPair;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Nối tầng calc với dữ liệu thật: giá trả sup của MỌI đợt đã nạp sẵn ({@link SupplierPriceWindows})
 * — mỗi dòng tra đúng đợt hiệu lực ở NGÀY GIÁ của nó (payment_date của đơn), giống đối soát doanh
 * thu — cộng resolve zone ship theo membership nguồn {@link PriceSource#SUPPLIER}.
 *
 * <p>Hai thứ đều đắt nếu hỏi lại từng dòng nên cache trong 1 lần chạy: đợt giá theo (variant, ngày)
 * và zone theo (location, country, state).
 */
public class SupplierCostPriceLookup implements SupplierPriceLookup {

  private static final Logger log = LoggerFactory.getLogger(SupplierCostPriceLookup.class);

  private final SupplierPriceWindows prices;
  private final ShippingZoneResolver zoneResolver;
  private final CountryCodeResolver countryCodeResolver;
  private final Set<String> sharedTagLocationIds;
  private final Map<String, SupplierPriceCells> cellsCache = new HashMap<>();

  /**
   * Đợt giá bị GHIM cho cả lượt tính (null = suy đợt theo ngày giá của từng dòng như thường).
   *
   * <p>Chỉ dùng cho chức năng "đối soát lại theo bảng giá ngày …": kế toán chọn một đợt cụ thể thì
   * mọi dòng ăn đúng đợt đó, không phụ thuộc payment_date. Các bảng phụ khác (bậc cân ship, thuế
   * nhập khẩu) VẪN theo ngày giá — chúng có cửa sổ riêng, không phải bảng giá trả sup.
   */
  private LocalDateTime pinnedWindow;

  private final Map<String, String> zoneCache = new HashMap<>();

  /**
   * @param sharedTagLocationIds location thuộc tag mà nhiều xưởng dùng chung — CHỈ những location
   *     này được đi nhánh suy zone từ giá, xem {@link #resolveZone}
   */
  public SupplierCostPriceLookup(
      SupplierPriceWindows prices,
      ShippingZoneResolver zoneResolver,
      CountryCodeResolver countryCodeResolver,
      Set<String> sharedTagLocationIds) {
    this.prices = prices;
    this.zoneResolver = zoneResolver;
    this.countryCodeResolver = countryCodeResolver;
    this.sharedTagLocationIds = sharedTagLocationIds;
  }

  /**
   * LUÔN trả về rỗng — phân hệ "Giá ship trả sup" đã bị bỏ hẳn (V119 drop 2 bảng, quyết định
   * 2026-09-10): đối soát giá vốn chỉ dùng bảng giá trả sup, không tính riêng phí ship xưởng nữa.
   *
   * <p>Ba calculator Breva/Hatta/Rocky đều có sẵn nhánh "bảng bậc cân rỗng thì bỏ qua phần ship",
   * nên phí ship về 0 mà KHÔNG phải sửa logic tính giá vốn — đó là lý do giữ nguyên method này thay
   * vì gỡ nó khỏi interface và sửa cả 3 calculator (rủi ro cao hơn nhiều cho một kết quả như nhau).
   */
  @Override
  public NavigableMap<Integer, BigDecimal> weightShipTiers(
      String workshopKey, String country, String productGroup, LocalDateTime at) {
    return Collections.emptyNavigableMap();
  }

  /** Ghim mọi dòng vào đúng một đợt giá trả sup — xem {@link #pinnedWindow}. */
  public void pinWindow(LocalDateTime applyFrom) {
    this.pinnedWindow = applyFrom;
    cellsCache.clear();
  }

  @Override
  public BigDecimal blankPrice(String variantId, LocalDateTime at) {
    return cells(variantId, at).blankPrice();
  }

  @Override
  public BigDecimal printFee(String variantId, String feeType, LocalDateTime at) {
    return cells(variantId, at).printFees().get(feeType);
  }

  @Override
  public BigDecimal[] addon(String variantId, String addonType, LocalDateTime at) {
    return pairOf(cells(variantId, at).addons().get(addonType));
  }

  @Override
  public BigDecimal[] shipping(
      String variantId, ShippingMethod method, String zone, LocalDateTime at) {
    return pairOf(cells(variantId, at).shipping().get(method.name() + "_" + zone));
  }

  @Override
  public BigDecimal weightGram(String variantId, LocalDateTime at) {
    return cells(variantId, at).weightGram();
  }

  @Override
  public String zone(String variantId, String locationId, String country, String addState) {
    if (locationId == null) {
      return null;
    }
    String key = variantId + "|" + locationId + "|" + country + "|" + addState;
    return zoneCache.computeIfAbsent(
        key, k -> resolveZone(variantId, locationId, country, addState));
  }

  /**
   * Zone theo bản đồ {@code shipping_zone_members} (theo TAG) như mọi luồng khác; ra {@code WW} thì
   * thử suy thêm từ CHÍNH các zone nhóm mà variant này có giá.
   *
   * <p>Vì sao cần nhánh suy: bản đồ lưu theo tag, mà một tag có thể gom nhiều xưởng KHÁC nhau (tag
   * {@code China} = Champy, EffiPrint, Xufa, Tayna, TianLong) — xưởng import sau ghi đè bản đồ của
   * xưởng trước, và đơn của xưởng trước âm thầm tụt về giá WW. May là zone key TỰ CHỨA danh sách mã
   * nước ({@code C_HK_ID_JP_KP_MO_MY_PH_SG_TH_TW_VN}) và giá ship lưu theo TỪNG VARIANT, nên suy
   * ngược từ giá của variant là ra đúng zone của ĐÚNG xưởng đó, không phụ thuộc bản đồ dùng chung.
   *
   * <p>Hai lớp chặn để KHÔNG đụng xưởng đang đúng: chỉ location thuộc tag DÙNG CHUNG nhiều xưởng
   * ({@code sharedTagLocationIds}) mới được vào nhánh này, và chỉ khi bản đồ đã trả {@code WW}. Tag
   * của riêng một xưởng thì bản đồ và giá luôn sinh từ cùng một file nên không bao giờ lệch — cho
   * qua nhánh suy là mở rủi ro không cần thiết.
   */
  private String resolveZone(String variantId, String locationId, String country, String addState) {
    String zone = zoneResolver.resolve(locationId, country, addState, PriceSource.SUPPLIER);
    if (!ShippingZones.WW.equals(zone)
        || variantId == null
        || !sharedTagLocationIds.contains(locationId)) {
      return zone;
    }
    return groupZoneOf(variantId, countryCodeResolver.toIso2(country)).orElse(zone);
  }

  /**
   * Zone nhóm country của variant có chứa mã nước này. Nhiều zone cùng chứa (bảng giá khai chồng
   * nhau) → lấy zone HẸP NHẤT (ít mã nhất = khai riêng, mới hơn) và ghi WARN để soát lại bảng giá.
   */
  private Optional<String> groupZoneOf(String variantId, String iso2) {
    if (iso2 == null) {
      return Optional.empty();
    }
    String code = iso2.trim().toUpperCase(Locale.ROOT);
    Set<String> matched =
        groupZones(variantId).stream()
            .filter(zone -> membersOf(zone).contains(code))
            .collect(Collectors.toSet());
    if (matched.size() > 1) {
      log.warn(
          "Variant {} có {} zone nhóm cùng chứa mã {} ({}) — lấy zone hẹp nhất, cần soát lại bảng"
              + " giá.",
          variantId,
          matched.size(),
          code,
          matched);
    }
    return matched.stream().min(Comparator.comparingInt(z -> membersOf(z).size()));
  }

  /** Các zone nhóm country ({@code C_…}) mà variant này có giá ship, ở MỌI đợt giá. */
  private Set<String> groupZones(String variantId) {
    Map<LocalDateTime, SupplierPriceCells> byWindow = prices.byVariant().get(variantId);
    if (byWindow == null) {
      return Set.of();
    }
    return byWindow.values().stream()
        .flatMap(cells -> cells.shipping().keySet().stream())
        .map(SupplierCostPriceLookup::zoneOfKey)
        .filter(zone -> zone != null && zone.startsWith(GROUP_PREFIX))
        .collect(Collectors.toSet());
  }

  /** Khoá ô ship là {@code <METHOD>_<ZONE>} — bỏ tiền tố method để lấy phần zone. */
  private static String zoneOfKey(String shippingKey) {
    for (ShippingMethod method : ShippingMethod.values()) {
      String prefix = method.name() + "_";
      if (shippingKey.startsWith(prefix)) {
        return shippingKey.substring(prefix.length());
      }
    }
    return null;
  }

  /** Mã nước của zone nhóm: {@code C_AU_NZ} → [AU, NZ]. */
  private static Set<String> membersOf(String groupZone) {
    return Set.of(groupZone.substring(GROUP_PREFIX.length()).split("_"));
  }

  private static final String GROUP_PREFIX = "C_";

  private SupplierPriceCells cells(String variantId, LocalDateTime at) {
    if (pinnedWindow != null) {
      return cellsCache.computeIfAbsent(
          variantId + "|pin", k -> prices.cellsAtWindow(variantId, pinnedWindow));
    }
    return cellsCache.computeIfAbsent(variantId + "|" + at, k -> prices.cellsAt(variantId, at));
  }

  private static BigDecimal[] pairOf(AmountPair pair) {
    return pair == null ? null : new BigDecimal[] {pair.first(), pair.adding()};
  }
}
