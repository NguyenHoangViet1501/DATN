package com.leadsgen.accounting.pricing.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

/**
 * Parser RIÊNG Snowdon: chỉ lấy khối USD, Design fee→addon, ship GB; + router dispatch theo tag.
 */
class SnowdonPriceParserTest {

  private final SnowdonPriceParser snowdon = new SnowdonPriceParser();

  private static AddonValue addon(ParsedPriceRow r, String type) {
    return r.addons().stream().filter(a -> type.equals(a.type())).findFirst().orElseThrow();
  }

  @Test
  void chỉLấyKhốiUSD_cóDesignFee_shipGB() {
    String csv =
        String.join(
            "\n",
            "Base cost,,,,,Production Service,,Production Service,Production Service (USD),,Production Service (USD),Shipping service,,Shipping service (USD),",
            "Base cost,,,,,Standard Price,,Design fee,Standard Price,,Design fee (USD),Economy,,Standard,",
            "Category,Product,Size name,Color,Shortcode,Starter,Diamond,,Starter,Diamond,,GB,,GB,",
            ",,,,,,,,,,,1st,Adding,1st,Adding",
            "Cat,Prod,S,All Color,UKG5000,£4.65,£4.15,£2.50,$6.10,$5.60,$2.75,£3.00,£0.50,$4.75,$0.99");
    ParsedPriceRow r = snowdon.parseSheet(new StringReader(csv)).rows().get(0);

    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("6.10"); // USD, không £
    assertThat(r.tierPrices().get(TierCode.DIAMOND)).isEqualByComparingTo("5.60");
    assertThat(addon(r, AddonType.DESIGN_FEE).firstAmount()).isEqualByComparingTo("2.75");
    assertThat(r.shippingPrices()).hasSize(1);
    ShippingValue gb = r.shippingPrices().get(0);
    assertThat(gb.method()).isEqualTo(ShippingMethod.STANDARD);
    assertThat(gb.firstAmount()).isEqualByComparingTo("4.75");
    assertThat(gb.addingAmount()).isEqualByComparingTo("0.99");
  }

  @Test
  void routerDispatchTheoTag() {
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

    // Location=Snowdon → SnowdonPriceParser: chỉ lấy khối USD (tier 6.10), có DESIGN_FEE.
    String snowdonCsv =
        String.join(
            "\n",
            "Base cost,,,,,,Production Service,,Production Service,Production Service (USD),,Production Service (USD)",
            "Base cost,,,,,,Standard Price,,Design fee,Standard Price,,Design fee (USD)",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Diamond,,Starter,Diamond,",
            ",,,,,,,,,,,",
            "Cat,Prod,S,All Color,UKG5000,Snowdon,£4.65,£4.15,£2.50,$6.10,$5.60,$2.75");
    ParsedPriceRow s = router.parseSheet(new StringReader(snowdonCsv)).rows().get(0);
    assertThat(s.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("6.10");
    assertThat(s.addons().stream().anyMatch(a -> AddonType.DESIGN_FEE.equals(a.type()))).isTrue();

    // Location khác (Zion) → parser chuẩn: KHÔNG lọc khối USD, KHÔNG có DESIGN_FEE.
    String stdCsv =
        String.join(
            "\n",
            ",,,,,,Production Service",
            ",,,,,,Standard Price",
            "Category,Product,Size name,Color,Shortcode,Location,Starter",
            ",,,,,,",
            "Cat,Prod,S,All color,USX,Zion,5.75");
    ParsedPriceRow z = router.parseSheet(new StringReader(stdCsv)).rows().get(0);
    assertThat(z.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("5.75");
    assertThat(z.addons().stream().noneMatch(a -> AddonType.DESIGN_FEE.equals(a.type()))).isTrue();
  }
}
