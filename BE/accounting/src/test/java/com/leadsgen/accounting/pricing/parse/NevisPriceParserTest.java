package com.leadsgen.accounting.pricing.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.io.StringReader;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Parser RIÊNG Nevis: tier VÀ side-fee theo ngày → chọn bản mới nhất ≤ hôm nay (2026-06-12). */
class NevisPriceParserTest {

  private final NevisPriceParser nevis =
      new NevisPriceParser(Clock.fixed(Instant.parse("2026-06-12T00:00:00Z"), ZoneOffset.UTC));

  @Test
  void tierVàSideFeeTheoNgày_bảnDatedThắngBaseline() {
    // tier: baseline 14.00 vs "(27.2.26)" 15.00 → 15.00. side Front/Back: baseline 5.00 vs
    // "Front/Back 27.2.26" 5.50 → cùng FRONT_BACK, lấy 5.50. ship GB thường = 3.99/0.99.
    String csv =
        String.join(
            "\n",
            ",,,,,,Production Service,Production Service,Production Service,Production Service,Shipping service,",
            ",,,,,,Standard Price,Standard Price (27.2.26),Second side price,Second side price,Standard,",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Starter,Front/Back,Front/Back 27.2.26,GB,",
            ",,,,,,,,,,1st,Adding",
            "Cat,Prod,S,All Color,UKX,Nevis,$14.00,$15.00,$5.00,$5.50,$3.99,$0.99");
    ParsedPriceRow r = nevis.parseSheet(new StringReader(csv)).rows().get(0);

    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("15.00");
    assertThat(r.sideFees()).containsKey("FRONT_BACK");
    assertThat(r.sideFees().get("FRONT_BACK"))
        .isEqualByComparingTo("5.50"); // dated thắng, KHÔNG tách fee rác
    ShippingValue gb =
        r.shippingPrices().stream()
            .filter(s -> s.method() == ShippingMethod.STANDARD && s.zone().equals("C_GB"))
            .findFirst()
            .orElseThrow();
    assertThat(gb.firstAmount()).isEqualByComparingTo("3.99");
    assertThat(gb.addingAmount()).isEqualByComparingTo("0.99");
  }

  @Test
  void routerRouteNevis() {
    PriceSheetParserRouter router =
        new PriceSheetParserRouter(
            new PriceSheetParser(),
            new SnowdonPriceParser(),
            new RockyPriceParser(),
            new PuraPriceParser(),
            new NevisPriceParser(
                Clock.fixed(Instant.parse("2026-06-12T00:00:00Z"), ZoneOffset.UTC)),
            new HattaPriceParser(),
            new EmoryPriceParser(),
            new MoraineSubDimensionPriceParser());
    String csv =
        String.join(
            "\n",
            ",,,,,,Production Service,Production Service",
            ",,,,,,Standard Price,Standard Price (27.2.26)",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Starter",
            ",,,,,,,",
            "Cat,Prod,S,All Color,UKX,Nevis,$14.00,$15.00");
    ParsedPriceRow r = router.parseSheet(new StringReader(csv)).rows().get(0);
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("15.00");
  }
}
