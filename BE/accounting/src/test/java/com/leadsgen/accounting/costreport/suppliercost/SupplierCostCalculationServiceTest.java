package com.leadsgen.accounting.costreport.suppliercost;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.costreport.calc.ChampySupplierCostCalculator;
import com.leadsgen.accounting.costreport.calc.SnapfoxSupplierCostCalculator;
import com.leadsgen.accounting.costreport.calc.SupplierCostCalculatorRegistry;
import com.leadsgen.accounting.costreport.calc.SupplierCostLine;
import com.leadsgen.accounting.costreport.calc.SupplierCostLineResult;
import com.leadsgen.accounting.costreport.calc.SupplierCostServices;
import com.leadsgen.accounting.costreport.calc.SupplierCostSides;
import com.leadsgen.accounting.costreport.calc.SupplierPriceLookup;
import com.leadsgen.accounting.costreport.calc.SupplierTaxLineInfo;
import com.leadsgen.accounting.location.domain.Location;
import com.leadsgen.accounting.pricing.CountryAliasRepository;
import com.leadsgen.accounting.pricing.CountryCodeResolver;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Chọn công thức theo TÊN LOCATION trước, rồi mới tới TAG.
 *
 * <p>Tag {@code China} gom 5 xưởng khác nhau (Champy, EffiPrint, Xufa, Tayna, TianLong) nên chọn
 * theo tag sẽ cho cả 5 chạy chung công thức của Champy. Ngược lại tag {@code Sierra} (Snapfox +
 * Snapfox TTS) đúng là MỘT xưởng nên vẫn phải chọn theo tag.
 */
class SupplierCostCalculationServiceTest {

  private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 8, 1, 0, 0);

  private final SupplierCostCalculationService service =
      new SupplierCostCalculationService(
          new SupplierCostCalculatorRegistry(
              List.of(new ChampySupplierCostCalculator(), new SnapfoxSupplierCostCalculator())),
          emptyCountryResolver());

  private static CountryCodeResolver emptyCountryResolver() {
    CountryAliasRepository repository = mock(CountryAliasRepository.class);
    when(repository.findAll()).thenReturn(List.of());
    CountryCodeResolver resolver = new CountryCodeResolver(repository);
    resolver.reload();
    return resolver;
  }

  /** Bảng giá tối giản: mọi variant có blank 9.72 và giá ship STANDARD × US. */
  private static SupplierPriceLookup prices() {
    return new SupplierPriceLookup() {
      @Override
      public BigDecimal blankPrice(String variantId, LocalDateTime at) {
        return new BigDecimal("9.72");
      }

      @Override
      public BigDecimal printFee(String variantId, String feeType, LocalDateTime at) {
        return null;
      }

      @Override
      public BigDecimal[] addon(String variantId, String addonType, LocalDateTime at) {
        return null;
      }

      @Override
      public BigDecimal[] shipping(
          String variantId, ShippingMethod method, String zone, LocalDateTime at) {
        return new BigDecimal[] {new BigDecimal("7.30"), new BigDecimal("3.65")};
      }

      @Override
      public BigDecimal weightGram(String variantId, LocalDateTime at) {
        return null;
      }

      @Override
      public java.util.NavigableMap<Integer, BigDecimal> weightShipTiers(
          String workshopKey, String country, String productGroup, LocalDateTime at) {
        return new java.util.TreeMap<>(); // không xưởng nào trong test này tính ship theo cân
      }

      @Override
      public String zone(String variantId, String locationId, String country, String addState) {
        return "US";
      }
    };
  }

  private static Location location(String id, String name, String tag) {
    Location location = new Location();
    location.setId(id);
    location.setName(name);
    location.setTag(tag);
    return location;
  }

  private static SupplierCostContext context() {
    return new SupplierCostContext(
        Map.of(),
        prices(),
        (variantId, at, shipToEu) -> null,
        Map.of(),
        Set.of(),
        Map.of(
            "loc-champy", location("loc-champy", "Champy", "China"),
            "loc-xufa", location("loc-xufa", "Xufa", "China"),
            "loc-snapfox", location("loc-snapfox", "Snapfox TTS", "Sierra")),
        Map.of(),
        Map.of());
  }

  private static SupplierCostLine line(String key, String locationId) {
    return new SupplierCostLine(
        key,
        "OD1",
        "PK1",
        "G|PK1",
        "v1",
        locationId,
        1,
        new SupplierCostSides(1, 0, 0),
        SupplierCostServices.NONE,
        "United States",
        null,
        ShippingMethod.STANDARD,
        new SupplierTaxLineInfo(PAID_AT, false, false, false, true, BigDecimal.ZERO));
  }

  private static SupplierCostLineResult resultOf(List<SupplierCostLineResult> rows, String key) {
    return rows.stream().filter(r -> key.equals(r.lineKey())).findFirst().orElseThrow();
  }

  @Test
  void locationChampy_dùngCôngThứcKhaiTheoTênDùTagLàChina() {
    List<SupplierCostLineResult> rows =
        service.compute(
            new SupplierCostCalculationService.Order(
                "OD1", "S1", "United States", List.of(line("l1", "loc-champy"))),
            context());

    SupplierCostLineResult r = resultOf(rows, "l1");
    assertThat(r.priced()).isTrue();
    assertThat(r.baseCost()).isEqualByComparingTo("9.72");
    assertThat(r.shippingFee()).isEqualByComparingTo("7.30");
  }

  @Test
  void xưởngKhácCùngTagChina_khôngĂnCôngThứcCủaChampy() {
    List<SupplierCostLineResult> rows =
        service.compute(
            new SupplierCostCalculationService.Order(
                "OD1", "S1", "United States", List.of(line("l1", "loc-xufa"))),
            context());

    SupplierCostLineResult r = resultOf(rows, "l1");
    assertThat(r.priced()).isFalse();
    assertThat(r.missingReason()).contains("China");
  }

  @Test
  void locationKhôngKhaiTheoTên_vẫnChọnTheoTagNhưCũ() {
    // "Snapfox TTS" không có calculator theo tên → tra tiếp tag Sierra và ăn công thức Snapfox.
    List<SupplierCostLineResult> rows =
        service.compute(
            new SupplierCostCalculationService.Order(
                "OD1", "S1", "United States", List.of(line("l1", "loc-snapfox"))),
            context());

    SupplierCostLineResult r = resultOf(rows, "l1");
    assertThat(r.priced()).isTrue();
    assertThat(r.baseCost()).isEqualByComparingTo("9.72");
  }

  @Test
  void đơnCóDòngỞHaiXưởngCùngTag_táchNhómĐúngTừngXưởng() {
    List<SupplierCostLineResult> rows =
        service.compute(
            new SupplierCostCalculationService.Order(
                "OD1",
                "S1",
                "United States",
                List.of(line("l1", "loc-champy"), line("l2", "loc-xufa"))),
            context());

    assertThat(resultOf(rows, "l1").priced()).isTrue();
    assertThat(resultOf(rows, "l2").priced()).isFalse();
  }
}
