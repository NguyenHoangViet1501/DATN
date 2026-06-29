package com.leadsgen.accounting.salereport.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadsgen.accounting.salereport.exception.SaleReportImportException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PaymentHistoryParserTest {

  private final PaymentHistoryParser parser = new PaymentHistoryParser();

  @Test
  void parse_successRowsEvenWhenHeaderHasBlankTrailingColumns() {
    String csv =
        "Type,Seller ID,Order ID,Method,Account,Amount,State,Created,Update,Transaction ID,,,,\n"
            + "Payment,A1,O1,Stripe,acct,10.50,Success,2026-06-05,,T1,,,,\n"
            + "Payment,A1,O2,Stripe,acct,11.00,Failed,2026-06-05,,T2,,,,\n";

    Map<String, BigDecimal> result = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    assertThat(result).containsOnlyKeys("O1");
    assertThat(result.get("O1")).isEqualByComparingTo("10.50");
  }

  @Test
  void parse_rejectsFileWithoutPaymentHistoryHeaders() {
    String csv = "Order ID,Status,Buyer Paid\nO1,success,10.50\n";

    assertThatThrownBy(() -> parser.parse(csv.getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(SaleReportImportException.class)
        .hasMessageContaining("Order ID, Amount, State");
  }
}
