package com.leadsgen.accounting.costreport.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class CostReportParserTest {

  private final CostReportParser parser = new CostReportParser();

  @Test
  void parse_keepsOnlySixCostColumns() {
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST,SUP_SHIPPING_FEE,SELLER_ID,BUYER_PAID\n"
            + "O1,P1,BSKU1,SSKU1,$3.50,1.20,A1,99.99\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows()).hasSize(1);
    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.orderId()).isEqualTo("O1");
    assertThat(row.packageId()).isEqualTo("P1");
    assertThat(row.burgerSku()).isEqualTo("BSKU1");
    assertThat(row.supSku()).isEqualTo("SSKU1");
    assertThat(row.supCost()).isEqualByComparingTo("3.50");
    assertThat(row.supShippingFee()).isEqualByComparingTo("1.20");
  }

  @Test
  void parse_readsCountryAndShippingMethodFromReport() {
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,COUNTRY,S_SHIPPING_METHOD,SUP_COST\n"
            + "O1,P1,BSKU1,SSKU1,United States,expedited,3.50\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.country()).isEqualTo("United States");
    assertThat(row.shippingMethod()).isEqualTo("expedited");
  }

  @Test
  void parse_missingCountryAndShippingMethodColumnsBecomeNull() {
    // Report cũ không có 2 cột này — vẫn phải import được, chỉ để trống.
    String csv = "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST\n" + "O1,P1,BSKU1,SSKU1,3.50\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.country()).isNull();
    assertThat(row.shippingMethod()).isNull();
  }

  @Test
  void parse_skipsRowsMissingOrderIdOrBurgerSku() {
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST,SUP_SHIPPING_FEE\n"
            + "O1,P1,BSKU1,SSKU1,3.50,1.20\n"
            + ",P2,BSKU2,SSKU2,4.00,2.00\n"
            + "O3,P3,,SSKU3,5.00,3.00\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(sheet.rows()).hasSize(1);
    assertThat(sheet.skipped()).isEqualTo(2);
  }

  @Test
  void parse_emptyOrNaCostBecomesNull() {
    String csv =
        "S_ORDER_ID,PACKAGE_ID,BURGER_SKU,SUP_SKU,SUP_COST,SUP_SHIPPING_FEE\n"
            + "O1,P1,BSKU1,SSKU1,,Na\n";

    ParsedCostSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    ParsedCostRow row = sheet.rows().get(0);
    assertThat(row.supCost()).isNull();
    assertThat(row.supShippingFee()).isNull();
  }

  @Test
  void parse_rejectsFileWithoutRequiredHeaders() {
    String csv = "Order ID,Cost\nO1,3.50\n";

    assertThatThrownBy(() -> parser.parse(csv.getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(CostReportImportException.class)
        .hasMessageContaining("S_ORDER_ID, BURGER_SKU");
  }
}
