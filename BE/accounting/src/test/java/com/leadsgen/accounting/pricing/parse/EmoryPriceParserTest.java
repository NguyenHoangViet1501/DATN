package com.leadsgen.accounting.pricing.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.ShippingZones;
import com.leadsgen.accounting.pricing.domain.TierCode;
import java.io.StringReader;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/**
 * Parser RIÊNG Emory: US theo ngày (bỏ peak-season), fan-out "WW, US State", ProActive scan-label.
 */
class EmoryPriceParserTest {

  private final EmoryPriceParser emory =
      new EmoryPriceParser(Clock.fixed(Instant.parse("2026-06-12T00:00:00Z"), ZoneOffset.UTC));

  private ShippingValue ship(ParsedPriceRow r, String zone) {
    return r.shippingPrices().stream()
        .filter(s -> s.method() == ShippingMethod.STANDARD && s.zone().equals(zone))
        .findFirst()
        .orElseThrow();
  }

  @Test
  void usTheoNgày_fanOutWwUsState_proActiveScanLabel() {
    String csv =
        String.join(
            "\n",
            ",,,,,,Production Service,Additional Service,Shipping service,,Shipping service,,Shipping service,,Shipping service,",
            ",,,,,,Standard Price,ProActive Tracking (Scan label),Standard,,Standard,,Standard,,Standard,",
            "Category,Product,Size name,Color,Shortcode,Location,Starter,Surcharge/Package,US (6.1.26),,US Surcharge Peak Season 6.1.26 (16.10.25-19.1.26),,US (10.2.26),,\"WW, US State (AA, AE)\",",
            ",,,,,,,,1st,Adding,1st,Adding,1st,Adding,1st,Adding",
            "Cat,Prod,S,All color,USX,Emory,$5.00,$0.50,$9.00,$1.00,$12.49,$1.50,$9.99,$1.20,$8.50,$2.50");
    ParsedPriceRow r = emory.parseSheet(new StringReader(csv)).rows().get(0);

    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("5.00");
    // ProActive (Scan label) bắt được.
    assertThat(
            r.addons().stream()
                .filter(a -> AddonType.PROACTIVE_TRACKING.equals(a.type()))
                .findFirst()
                .orElseThrow()
                .firstAmount())
        .isEqualByComparingTo("0.50");
    // Standard US: lấy 10.2.26 (mới nhất ≤ hôm nay), KHÔNG phải 6.1.26 (9.00) hay peak (12.49).
    ShippingValue us = ship(r, ShippingZones.US);
    assertThat(us.firstAmount()).isEqualByComparingTo("9.99");
    assertThat(us.addingAmount()).isEqualByComparingTo("1.20");
    // Fan-out "WW, US State" → cả 2 zone cùng giá 8.50/2.50.
    assertThat(ship(r, ShippingZones.WW).firstAmount()).isEqualByComparingTo("8.50");
    assertThat(ship(r, ShippingZones.US_STATE).firstAmount()).isEqualByComparingTo("8.50");
    assertThat(ship(r, ShippingZones.US_STATE).addingAmount()).isEqualByComparingTo("2.50");
  }
}
