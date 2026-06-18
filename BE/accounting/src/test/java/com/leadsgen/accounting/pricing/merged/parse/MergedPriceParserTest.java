package com.leadsgen.accounting.pricing.merged.parse;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.pricing.domain.AddonType;
import com.leadsgen.accounting.pricing.domain.ShippingMethod;
import com.leadsgen.accounting.pricing.domain.TierCode;
import com.leadsgen.accounting.pricing.parse.ShippingValue;
import java.io.StringReader;
import org.junit.jupiter.api.Test;

class MergedPriceParserTest {

  private final MergedPriceParser parser = new MergedPriceParser();

  // 3 tầng header: dòng 0 rác; dòng 1 nhóm method (Standard ffill); dòng 2 tên cột. Data từ dòng 4.
  private static final String SAMPLE =
      ",,,,,,,,,,,,,,,\n"
          + ",,,,,Standard,,,,,,,,,,\n"
          + "Catergory,SKU,Product name,Color,Size,Starter,US Shipping fee/Item,US Addition Shipping Fee,"
          + "GB Shipping Fee,GB Addition Shipping Fee,2nd Printing Side,Sleeve Printing fee,"
          + "GB Express Shipping fee,GB Express Adding shipping fee,Shipping Group,location\n"
          + "Printed in EU,EUBH,Accent Mug,Black,11oz,7.5,Na,Na,6.75,2.99,1.5,3.5,4.2,1.1,BGP-SG-052,rocky\n";

  @Test
  void parsesMergedRow_skuTierShippingPerCountry_addonSideLocationCategory() {
    ParsedMergedSheet sheet = parser.parse(new StringReader(SAMPLE));

    assertThat(sheet.rows()).hasSize(1);
    ParsedMergedRow r = sheet.rows().get(0);
    assertThat(r.sku()).isEqualTo("EUBH");
    assertThat(r.productName()).isEqualTo("Accent Mug");
    assertThat(r.category()).isEqualTo("Printed in EU");
    assertThat(r.color()).isEqualTo("Black");
    assertThat(r.size()).isEqualTo("11oz");
    assertThat(r.locationLabel()).isEqualTo("rocky");
    assertThat(r.shippingGroup()).isEqualTo("BGP-SG-052");
    assertThat(r.tierPrices().get(TierCode.STARTER)).isEqualByComparingTo("7.5");
    assertThat(r.sideFees().get("FRONT_BACK")).isEqualByComparingTo("1.5");
    assertThat(r.addons())
        .anySatisfy(
            a -> {
              assertThat(a.type()).isEqualTo(AddonType.SLEEVE_PRINTING);
              assertThat(a.firstAmount()).isEqualByComparingTo("3.5");
            });
    assertThat(r.shippingPrices())
        .noneMatch(s -> s.zone().equals("US"))
        .anySatisfy(s -> assertGb(s, ShippingMethod.STANDARD, "6.75", "2.99"))
        .anySatisfy(s -> assertGb(s, ShippingMethod.EXPRESS, "4.2", "1.1"));
    assertThat(sheet.zones()).anySatisfy(z -> assertThat(z.zoneKey()).isEqualTo("C_GB"));
  }

  private static void assertGb(ShippingValue s, ShippingMethod m, String first, String adding) {
    if (s.method() == m && s.zone().equals("C_GB")) {
      assertThat(s.firstAmount()).isEqualByComparingTo(first);
      assertThat(s.addingAmount()).isEqualByComparingTo(adding);
    }
  }
}
