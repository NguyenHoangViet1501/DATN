package com.leadsgen.accounting.costreport.suppliercost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.pricing.CountryAliasRepository;
import com.leadsgen.accounting.pricing.CountryCodeResolver;
import com.leadsgen.accounting.pricing.ShippingZoneResolver;
import com.leadsgen.accounting.pricing.domain.CountryAlias;
import com.leadsgen.accounting.pricing.domain.PriceSource;
import com.leadsgen.accounting.pricing.supplier.SupplierPriceLoader.SupplierPriceWindows;
import com.leadsgen.accounting.pricing.supplier.dto.SupplierPriceCells;
import com.leadsgen.accounting.pricing.supplier.ship.SupplierShipWeightLoader.ShipWeightWindows;
import com.leadsgen.accounting.product.dto.AmountPair;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Suy zone ship từ CHÍNH giá của variant khi bản đồ zone (theo TAG) không có nước đó.
 *
 * <p>Bối cảnh: {@code shipping_zone_members} lưu theo tag, mà tag {@code China} gom 5 xưởng khác
 * nhau — xưởng import sau ghi đè bản đồ của xưởng trước nên đơn của xưởng trước tụt về WW. Zone key
 * tự chứa danh sách mã nước và giá ship lưu theo TỪNG VARIANT, nên suy ngược từ giá là ra đúng zone
 * của đúng xưởng đó.
 */
class SupplierCostPriceLookupTest {

  private static final LocalDateTime WINDOW = LocalDateTime.of(2026, 5, 1, 0, 0);
  private static final String ASIA = "C_HK_ID_JP_KP_MO_MY_PH_SG_TH_TW_VN";
  private static final String EU = "C_AT_DE_FR_GB";

  private final ShippingZoneResolver zoneResolver = mock(ShippingZoneResolver.class);

  /** Bảng alias chỉ cần vài nước cho test — resolver thật load 1 lần vào map. */
  private static CountryCodeResolver countryResolver() {
    CountryAliasRepository repository = mock(CountryAliasRepository.class);
    when(repository.findAll())
        .thenReturn(
            List.of(
                alias("JAPAN", "JP"),
                alias("GERMANY", "DE"),
                alias("BRAZIL", "BR"),
                alias("POLAND", "PL")));
    CountryCodeResolver resolver = new CountryCodeResolver(repository);
    resolver.reload();
    return resolver;
  }

  private static CountryAlias alias(String name, String iso2) {
    CountryAlias a = new CountryAlias();
    a.setCountryName(name);
    a.setIso2(iso2);
    return a;
  }

  /** Variant có giá ship cho 2 zone nhóm + WW (giống bảng giá Champy). */
  private static SupplierPriceWindows windows(String... zones) {
    Map<String, AmountPair> shipping = new java.util.LinkedHashMap<>();
    for (String zone : zones) {
      shipping.put("STANDARD_" + zone, new AmountPair(new BigDecimal("4.00"), BigDecimal.ZERO));
    }
    SupplierPriceCells cells =
        new SupplierPriceCells(
            null, null, null, new BigDecimal("9.72"), Map.of(), Map.of(), shipping);
    // Map.of KHÔNG nhận value null; window mở (chưa có ngày kết thúc) nên phải dùng HashMap.
    Map<LocalDateTime, LocalDateTime> window = new java.util.HashMap<>();
    window.put(WINDOW, null);
    return new SupplierPriceWindows(Map.of("v1", Map.of(WINDOW, cells)), Map.of("v1", window));
  }

  /**
   * Bậc ship theo cân: tra bằng TÊN NƯỚC của đơn, tầng này tự đổi sang ISO2 và chọn đợt theo ngày
   * thanh toán — công thức chỉ việc nhận bảng bậc.
   */
  @Test
  void bậcShipTheoCân_đổiTênNướcSangIso2VàChọnĐợtTheoNgày() {
    java.util.Map<java.time.LocalDateTime, java.time.LocalDateTime> windows =
        new java.util.HashMap<>();
    windows.put(WINDOW, null);
    java.util.NavigableMap<Integer, BigDecimal> tiers = new java.util.TreeMap<>();
    tiers.put(249, new BigDecimal("4.38"));
    tiers.put(499, new BigDecimal("4.53"));
    ShipWeightWindows ship =
        new ShipWeightWindows(
            Map.of("Rocky", windows), Map.of("Rocky|" + WINDOW + "|PL|ALL", tiers));
    SupplierCostPriceLookup lookup =
        new SupplierCostPriceLookup(
            SupplierPriceWindows.empty(), ship, zoneResolver, countryResolver(), Set.of());

    assertThat(lookup.weightShipTiers("Rocky", "Poland", "ALL", WINDOW.plusDays(5)))
        .containsEntry(249, new BigDecimal("4.38"))
        .containsEntry(499, new BigDecimal("4.53"));
    // Nhóm/nước/xưởng không có giá → rỗng, để công thức tự quyết fallback.
    assertThat(lookup.weightShipTiers("Rocky", "Poland", "POSTER", WINDOW)).isEmpty();
    assertThat(lookup.weightShipTiers("Rocky", "Norway", "ALL", WINDOW)).isEmpty();
    assertThat(lookup.weightShipTiers("Rocky UK", "Poland", "ALL", WINDOW)).isEmpty();
  }

  /** Location thuộc tag DÙNG CHUNG nhiều xưởng (China) → được đi nhánh suy zone. */
  private SupplierCostPriceLookup lookup(SupplierPriceWindows prices) {
    return new SupplierCostPriceLookup(
        prices,
        ShipWeightWindows.empty(),
        zoneResolver,
        countryResolver(),
        Set.of("loc-champy", "loc-xufa"));
  }

  /** Location thuộc tag của RIÊNG một xưởng → KHÔNG được suy, giữ nguyên kết quả bản đồ. */
  private SupplierCostPriceLookup lookupSoloTag(SupplierPriceWindows prices) {
    return new SupplierCostPriceLookup(
        prices, ShipWeightWindows.empty(), zoneResolver, countryResolver(), Set.of());
  }

  /** Bản đồ zone theo tag không có nước đó → resolver trả WW. */
  private void mapHasNothing() {
    lenient()
        .when(zoneResolver.resolve(anyString(), any(), any(), any(PriceSource.class)))
        .thenReturn("WW");
  }

  @Test
  void bảnĐồMấtNướcĐó_suyZoneTừGiáCủaVariant() {
    mapHasNothing();

    String zone = lookup(windows(ASIA, EU, "WW")).zone("v1", "loc-champy", "Japan", null);

    assertThat(zone).isEqualTo(ASIA);
  }

  @Test
  void variantKhôngCóZoneNhómChứaNướcĐó_vẫnLàWw() {
    mapHasNothing();

    // Brazil không nằm trong zone nhóm nào của variant → giữ WW (đúng: xưởng không khai giá BR).
    String zone = lookup(windows(ASIA, EU, "WW")).zone("v1", "loc-champy", "Brazil", null);

    assertThat(zone).isEqualTo("WW");
  }

  @Test
  void nướcChưaCóAlias_khôngSuyBừa() {
    mapHasNothing();

    String zone = lookup(windows(ASIA, EU, "WW")).zone("v1", "loc-champy", "Iceland", null);

    assertThat(zone).isEqualTo("WW");
  }

  @Test
  void variantChỉCóGiáUsWw_khôngSuyRaZoneNào() {
    mapHasNothing();

    String zone = lookup(windows("US", "WW")).zone("v1", "loc-xufa", "Japan", null);

    assertThat(zone).isEqualTo("WW");
  }

  /**
   * Bản đồ CÓ nước đó → dùng nguyên kết quả bản đồ, không suy gì (không đổi số xưởng đang đúng).
   */
  @Test
  void bảnĐồCóNướcĐó_giữNguyênKếtQuảBảnĐồ() {
    lenient()
        .when(zoneResolver.resolve(anyString(), any(), any(), any(PriceSource.class)))
        .thenReturn("C_DE");

    String zone = lookup(windows(ASIA, EU, "WW")).zone("v1", "loc-rocky", "Germany", null);

    assertThat(zone).isEqualTo("C_DE");
  }

  @Test
  void đơnUsKhôngĐiNhánhSuy() {
    lenient()
        .when(zoneResolver.resolve(anyString(), any(), any(), any(PriceSource.class)))
        .thenReturn("US");

    String zone = lookup(windows(ASIA, EU, "WW")).zone("v1", "loc-champy", "United States", "CA");

    assertThat(zone).isEqualTo("US");
  }

  /**
   * Xưởng có tag riêng: bản đồ và giá luôn sinh từ cùng một file nên không cần suy — giữ nguyên WW
   * để không đổi hành vi của 14 xưởng còn lại.
   */
  @Test
  void xưởngCóTagRiêng_khôngĐiNhánhSuy_dùBảngGiáCóZoneNhóm() {
    mapHasNothing();

    String zone = lookupSoloTag(windows(ASIA, EU, "WW")).zone("v1", "loc-rocky", "Japan", null);

    assertThat(zone).isEqualTo("WW");
  }

  @Test
  void thiếuLocation_trảNull() {
    assertThat(lookup(windows(ASIA)).zone("v1", null, "Japan", null)).isNull();
  }
}
