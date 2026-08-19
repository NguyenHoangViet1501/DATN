package com.leadsgen.accounting.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadsgen.accounting.reconciliation.dto.LineCorrection;
import com.leadsgen.accounting.reconciliation.exception.ReconciliationException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Đọc cột Discount trên file "đơn chưa khớp" đã sửa tay (logic thuần, không cần Spring context). */
class ReconciliationCorrectionParserTest {

  private final ReconciliationCorrectionParser parser = new ReconciliationCorrectionParser();

  private static byte[] csv(String discountCell) {
    String header = "Order ID,Package,Ship seq,SKU,Tổng base tính,Ship (tính),Discount,Ghi chú\n";
    String row = "O1,P1,1,S1,10.00,2.00," + discountCell + ",\n";
    return (header + row).getBytes(StandardCharsets.UTF_8);
  }

  @Test
  void docDiscountLaSoTienTuyetDoi() {
    List<LineCorrection> out = parser.parse(csv("5"));

    assertThat(out).singleElement().satisfies(c -> {
      assertThat(c.orderId()).isEqualTo("O1");
      // 5 = 5 ĐÔ, đúng ngữ nghĩa cột DISCOUNT của sale report — KHÔNG phải 5%.
      assertThat(c.discountSelf()).isEqualByComparingTo("5");
    });
  }

  @Test
  void oDiscountTrongThiKhongSua() {
    assertThat(parser.parse(csv("")).get(0).discountSelf()).isNull();
  }

  @Test
  void discountGhiPhanTramThiBaoLoiRoRang() {
    // Chặn thay vì lặng lẽ bỏ qua: người nhập hiểu sai đơn vị mà không báo thì đơn sẽ được tính lại
    // với discount 0 trong khi họ tưởng đã giảm 5%.
    assertThatThrownBy(() -> parser.parse(csv("5%")))
        .isInstanceOf(ReconciliationException.class)
        .hasMessageContaining("SỐ TIỀN");
  }

  @Test
  void fileKhongCoCotDiscountVanDocDuocCacCotKhac() {
    byte[] content =
        ("Order ID,Package,Ship seq,SKU,Tổng base tính\nO1,P1,1,S1,10.00\n")
            .getBytes(StandardCharsets.UTF_8);

    List<LineCorrection> out = parser.parse(content);

    assertThat(out).singleElement().satisfies(c -> {
      assertThat(c.baseSelf()).isEqualByComparingTo("10.00");
      assertThat(c.discountSelf()).isNull();
    });
  }
}
