package com.leadsgen.accounting.pricing.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.PricingFixtures;
import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Parse header 4 tầng động trên fixture inline (layout Matterhorn + layout Sierra mở rộng). */
class PriceSheetParserTest {

  private final PriceSheetParser parser = new PriceSheetParser();

  private List<ParsedPriceRow> parse(String csv) {
    return parser.parse(new StringReader(csv));
  }

  @Test
  void parsesTiersSideFeesAddonsShipping() {
    List<ParsedPriceRow> rows =
        parse(
            PricingFixtures.standardCsv(
                List.<String[]>of(PricingFixtures.standardRow("USG5000", "S", "All color"))));
    assertThat(rows).hasSize(1);

    ParsedPriceRow r = rows.get(0);
    assertThat(r.isAllColor()).isTrue();
    assertThat(r.locationLabel()).isEqualTo("Matterhorn");

    // tier (Standard Price)
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("6.75");
    assertThat(r.tierPrices().get(TierCode.DIAMOND)).isEqualByComparingTo("6.25");

    // side_fee (Second side price)
    assertThat(r.sideFees()).containsKeys("FRONT_BACK", "SLEEVE");
    assertThat(r.sideFees().get("FRONT_BACK")).isEqualByComparingTo("4");

    // addon: PRIORITY (1.25/1.25); ORDER_WITH_LABEL = Na/Na → không có; ProActive first=0.5
    assertThat(addon(r, AddonType.PRIORITY).firstAmount()).isEqualByComparingTo("1.25");
    assertThat(r.addons().stream().noneMatch(a -> a.type() == AddonType.ORDER_WITH_LABEL)).isTrue();
    assertThat(addon(r, AddonType.PROACTIVE_TRACKING).firstAmount()).isEqualByComparingTo("0.5");

    // shipping: Economy US 5.99/1.5 (cột Adding trống tên cột vẫn parse đúng), US_STATE 8.99, WW Na
    ShippingValue economyUs = shipping(r, ShippingMethod.ECONOMY, ShippingZones.US);
    assertThat(economyUs.firstAmount()).isEqualByComparingTo("5.99");
    assertThat(economyUs.addingAmount()).isEqualByComparingTo("1.5");
    assertThat(shipping(r, ShippingMethod.ECONOMY, ShippingZones.US_STATE).firstAmount())
        .isEqualByComparingTo("8.99");
    assertThat(r.shippingPrices().stream().noneMatch(s -> s.zone().equals(ShippingZones.WW)))
        .isTrue();
  }

  @Test
  void parsesDynamicSideFeeColumns() {
    List<ParsedPriceRow> rows = parse(PricingFixtures.sierraCsv());
    assertThat(rows).hasSize(1);

    // Tập cột Second side price đổi theo nhà cung cấp → fee_type động
    assertThat(rows.get(0).sideFees())
        .containsKeys("FRONT_BACK", "SURCHARGE_FRONT_OVERSIZE", "YOKE", "HOOD");
  }

  private static AddonValue addon(ParsedPriceRow r, AddonType type) {
    return r.addons().stream().filter(a -> a.type() == type).findFirst().orElseThrow();
  }

  private static ShippingValue shipping(ParsedPriceRow r, ShippingMethod m, String zoneKey) {
    return r.shippingPrices().stream()
        .filter(s -> s.method() == m && s.zone().equals(zoneKey))
        .findFirst()
        .orElseThrow();
  }
}
