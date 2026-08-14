package com.leadsgen.accounting.pricing.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

/**
 * Parser RIÊNG Pura: tier lấy "Standard Price Update", Design fee, zone "Rest of EU (...)" + "US,
 * WW".
 */
class PuraPriceParserTest {

  private final PuraPriceParser pura = new PuraPriceParser();

  private static AddonValue addon(ParsedPriceRow r, String type) {
    return r.addons().stream().filter(a -> type.equals(a.type())).findFirst().orElseThrow();
  }

  private ShippingValue ship(ParsedPriceRow r, ShippingMethod m, String zone) {
    return r.shippingPrices().stream()
        .filter(s -> s.method() == m && s.zone().equals(zone))
        .findFirst()
        .orElseThrow();
  }

  @Test
  void tierLấyUpdate_designFee_restOfEU_usWw() {
    String csv =
        String.join(
            "\n",
            ",,,,,,Production Service,Production Service,Production Service,Shipping service,,Shipping service,,Shipping service,",
            ",,,,,,Standard Price,Standard Price Update,Design fee,Standard,,Standard,,Express,",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Starter,,\"Rest of EU (PL,NL,FI)\",,\"US, WW\",,\"US, WW\",",
            ",,,,,,,,,1st,Adding,1st,Adding,1st,Adding",
            "Cat,Prod,S,All Color,EUX,Pura,$5.85,$6.40,$2.75,$10.99,$4.99,$4.50,$1.99,$7.99,$3.99");
    ParsedPriceRow r = pura.parseSheet(new StringReader(csv)).rows().get(0);

    // Tier lấy bản Update (6.40), KHÔNG phải baseline 5.85.
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("6.40");
    // Design fee → DESIGN_FEE.
    assertThat(addon(r, AddonType.DESIGN_FEE).firstAmount()).isEqualByComparingTo("2.75");
    // Rest of EU (PL,NL,FI) → country-group C_FI_NL_PL (sorted).
    ShippingValue restEu = ship(r, ShippingMethod.STANDARD, "C_FI_NL_PL");
    assertThat(restEu.firstAmount()).isEqualByComparingTo("10.99");
    assertThat(restEu.addingAmount()).isEqualByComparingTo("4.99");
    // "US, WW" gộp → C_US_WW, ở cả Standard và Express.
    assertThat(ship(r, ShippingMethod.STANDARD, "C_US_WW").firstAmount())
        .isEqualByComparingTo("4.50");
    assertThat(ship(r, ShippingMethod.EXPRESS, "C_US_WW").firstAmount())
        .isEqualByComparingTo("7.99");
  }

  @Test
  void routerRoutePura() {
    PriceSheetParserRouter router =
        new PriceSheetParserRouter(
            new PriceSheetParser(),
            new SnowdonPriceParser(),
            new RockyPriceParser(),
            new PuraPriceParser(),
            new NevisPriceParser(),
            new HattaPriceParser(),
            new EmoryPriceParser(),
            new MoraineSubDimensionPriceParser());
    String csv =
        String.join(
            "\n",
            ",,,,,,Production Service,Production Service,Production Service",
            ",,,,,,Standard Price,Standard Price Update,Design fee",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Starter,",
            ",,,,,,,,",
            "Cat,Prod,S,All Color,EUX,Pura,$5.85,$6.40,$2.75");
    ParsedPriceRow r = router.parseSheet(new StringReader(csv)).rows().get(0);
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("6.40");
    assertThat(r.addons().stream().anyMatch(a -> AddonType.DESIGN_FEE.equals(a.type()))).isTrue();
  }
}
