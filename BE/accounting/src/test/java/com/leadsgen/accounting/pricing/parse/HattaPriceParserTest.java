package com.leadsgen.accounting.pricing.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

/**
 * Parser RIÊNG Hatta: cắt theo vị trí từ marker USD ("Standard Price (USD rate 1.2)"); bỏ khối €.
 */
class HattaPriceParserTest {

  private final HattaPriceParser hatta = new HattaPriceParser();

  @Test
  void chỉLấyKhốiUSD_cắtTheoVịTrí() {
    // EUR (col6-8) đứng trước, USD (col9-11) bắt đầu ở "Standard Price (USD rate 1.2)" → chỉ lấy
    // USD.
    String csv =
        String.join(
            "\n",
            ",,,,,,Production Service,Production Service,Shipping service,Production Service,Production Service,Shipping fee",
            ",,,,,,Standard Price,Second side price,Standard,Standard Price (USD rate 1.2),Second side price,Standard",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Front/Back,DE,Starter,Front/Back,DE",
            ",,,,,,,,1st,,,1st",
            "Cat,Prod,S,All color,EUX,Hatta,€16.25,€4.00,€4.99,$19.50,$4.80,$5.99");
    ParsedPriceRow r = hatta.parseSheet(new StringReader(csv)).rows().get(0);

    assertThat(r.tierPrices().get(TierCode.STARTER))
        .isEqualByComparingTo("19.50"); // USD, KHÔNG €16.25
    assertThat(r.sideFees().get("FRONT_BACK")).isEqualByComparingTo("4.80"); // USD
    ShippingValue de =
        r.shippingPrices().stream()
            .filter(s -> s.method() == ShippingMethod.STANDARD && s.zone().equals("C_DE"))
            .findFirst()
            .orElseThrow();
    assertThat(de.firstAmount()).isEqualByComparingTo("5.99"); // USD shipping fee, KHÔNG €4.99
  }

  @Test
  void routerRouteHatta() {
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
            ",,,,,,Production Service,Production Service",
            ",,,,,,Standard Price,Standard Price (USD rate 1.2)",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Starter",
            ",,,,,,,",
            "Cat,Prod,S,All color,EUX,Hatta,€16.25,$19.50");
    ParsedPriceRow r = router.parseSheet(new StringReader(csv)).rows().get(0);
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("19.50");
  }
}
