package com.leadsgen.accounting.pricing.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.io.StringReader;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/**
 * Parser RIÊNG Rocky: chọn bản giá theo NGÀY gần hôm nay nhất; tier dated thắng baseline; giữ tag.
 */
class RockyPriceParserTest {

  // "Hôm nay" cố định = 2026-06-12 để test tất định.
  private final RockyPriceParser rocky =
      new RockyPriceParser(Clock.fixed(Instant.parse("2026-06-12T00:00:00Z"), ZoneOffset.UTC));

  private ShippingValue ship(ParsedPriceRow r, String zone) {
    return r.shippingPrices().stream()
        .filter(s -> s.method() == ShippingMethod.STANDARD && s.zone().equals(zone))
        .findFirst()
        .orElseThrow();
  }

  @Test
  void chọnNgàyGầnHiệnTạiNhất_tierDatedThắngBaseline_giữTagRockyUK() {
    // tier: baseline 5.00 vs "Standard Price 27.2.26"=6.00 → lấy bản có ngày (6.00).
    // ship GB: 12.2.26=3.0/0.5, 13.4.26=4.0/0.9, 1.1.99 (tương lai)=9.9 → lấy 13.4.26 (4.0/0.9).
    // ship US (không ngày) = 7.0/1.0. Location 'Rocky UK' giữ nguyên.
    String csv =
        String.join(
            "\n",
            ",,,,,,Production Service,Production Service,Shipping service,,Shipping service,,Shipping service,,Shipping service,",
            ",,,,,,Standard Price,Standard Price 27.2.26,Standard,,Standard,,Standard,,Standard,",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Starter,GB (12.2.26),,GB (13.4.26),,GB (1.1.99),,US,",
            ",,,,,,,,1st,Adding,1st,Adding,1st,Adding,1st,Adding",
            "Cat,Prod,S,All color,RKX,Rocky UK,$5.00,$6.00,$3.0,$0.5,$4.0,$0.9,$9.9,$9.9,$7.0,$1.0");
    ParsedPriceRow r = rocky.parseSheet(new StringReader(csv)).rows().get(0);

    assertThat(r.locationLabel()).isEqualTo("Rocky UK"); // KHÔNG normalize
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("6.00"); // dated thắng

    ShippingValue gb = ship(r, "C_GB");
    assertThat(gb.firstAmount()).isEqualByComparingTo("4.0"); // 13.4.26, KHÔNG phải 3.0 hay 9.9
    assertThat(gb.addingAmount()).isEqualByComparingTo("0.9");

    ShippingValue us = ship(r, "US");
    assertThat(us.firstAmount()).isEqualByComparingTo("7.0");
  }

  @Test
  void routerRouteRockyVàRockyUK() {
    PriceSheetParserRouter router =
        new PriceSheetParserRouter(
            new PriceSheetParser(),
            new SnowdonPriceParser(),
            new RockyPriceParser(
                Clock.fixed(Instant.parse("2026-06-12T00:00:00Z"), ZoneOffset.UTC)),
            new PuraPriceParser(),
            new NevisPriceParser(),
            new HattaPriceParser(),
            new EmoryPriceParser(),
            new MoraineSubDimensionPriceParser());
    String head =
        String.join(
            "\n",
            ",,,,,,Production Service,Production Service",
            ",,,,,,Standard Price,Standard Price 27.2.26",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Starter",
            ",,,,,,,",
            "Cat,Prod,S,All color,RKX,%s,$5.00,$6.00");
    // Cả "Rocky" lẫn "Rocky UK" → RockyPriceParser → tier dated 6.00 thắng baseline.
    for (String tag : new String[] {"Rocky", "Rocky UK"}) {
      ParsedPriceRow r =
          router.parseSheet(new StringReader(String.format(head, tag))).rows().get(0);
      assertThat(r.tierPrices().get(TierCode.STARTER)).as(tag).isEqualByComparingTo("6.00");
    }
  }
}
