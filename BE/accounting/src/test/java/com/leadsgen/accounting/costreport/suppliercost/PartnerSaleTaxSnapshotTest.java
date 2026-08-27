package com.leadsgen.accounting.costreport.suppliercost;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Đọc thuế suất sale tax từ cột S_PARTNER_TAX_SNAPSHOT của Sale report. */
class PartnerSaleTaxSnapshotTest {

  /** Chuỗi THẬT của đơn A35944-CT-5781567 (RVPrint, ship bang NY). */
  private static final String NY_SNAPSHOT =
      "{\"taxType\":\"SALE_TAX\",\"backfill\":true,\"amount\":3.14,\"selfLabel\":0,"
          + "\"rules\":[{\"id\":\"ptx_rvprint_ny\",\"compute\":\"PERCENT\",\"value\":0.0854,"
          + "\"base\":\"PRODUCT_PLUS_SHIP\",\"config\":{\"shipping_state\":\"NY\"}}]}";

  @Test
  void đọcĐúngThuếSuấtCủaSnapshotThật() {
    assertThat(PartnerSaleTaxSnapshot.rateOf(NY_SNAPSHOT)).isEqualByComparingTo("0.0854");
  }

  @Test
  void nhiềuRulePercent_thìCộngLại() {
    // Bang xếp nhiều tầng thuế (state + county) → tổng thuế suất.
    String json =
        "{\"taxType\":\"SALE_TAX\",\"rules\":["
            + "{\"compute\":\"PERCENT\",\"value\":0.04,\"base\":\"PRODUCT_PLUS_SHIP\"},"
            + "{\"compute\":\"PERCENT\",\"value\":0.0454,\"base\":\"PRODUCT_PLUS_SHIP\"}]}";

    assertThat(PartnerSaleTaxSnapshot.rateOf(json)).isEqualByComparingTo("0.0854");
  }

  @Test
  void ôTrốngHoặcNull_thìKhôngCóThuế() {
    assertThat(PartnerSaleTaxSnapshot.rateOf(null)).isNull();
    assertThat(PartnerSaleTaxSnapshot.rateOf("")).isNull();
    assertThat(PartnerSaleTaxSnapshot.rateOf("   ")).isNull();
  }

  @Test
  void loạiThuếKhác_thìKhôngThuộcLuậtNày() {
    String json =
        "{\"taxType\":\"VAT\",\"rules\":[{\"compute\":\"PERCENT\",\"value\":0.19,"
            + "\"base\":\"PRODUCT_PLUS_SHIP\"}]}";

    assertThat(PartnerSaleTaxSnapshot.rateOf(json)).isNull();
  }

  @Test
  void ruleKhôngĐúngKhuônĐãChốt_thìKhôngTính() {
    // compute khác PERCENT (vd số tiền cố định) → chưa có luật, KHÔNG đoán.
    String fixed =
        "{\"taxType\":\"SALE_TAX\",\"rules\":[{\"compute\":\"FIXED\",\"value\":3.14,"
            + "\"base\":\"PRODUCT_PLUS_SHIP\"}]}";
    // base khác PRODUCT_PLUS_SHIP → căn thuế khác, KHÔNG đoán.
    String otherBase =
        "{\"taxType\":\"SALE_TAX\",\"rules\":[{\"compute\":\"PERCENT\",\"value\":0.0854,"
            + "\"base\":\"PRODUCT_ONLY\"}]}";

    assertThat(PartnerSaleTaxSnapshot.rateOf(fixed)).isNull();
    assertThat(PartnerSaleTaxSnapshot.rateOf(otherBase)).isNull();
  }

  @Test
  void jsonHỏngHoặcThiếuValue_thìKhôngTính() {
    assertThat(PartnerSaleTaxSnapshot.rateOf("{taxType: SALE_TAX")).isNull();
    assertThat(
            PartnerSaleTaxSnapshot.rateOf(
                "{\"taxType\":\"SALE_TAX\",\"rules\":[{\"compute\":\"PERCENT\","
                    + "\"base\":\"PRODUCT_PLUS_SHIP\"}]}"))
        .isNull();
    assertThat(
            PartnerSaleTaxSnapshot.rateOf(
                "{\"taxType\":\"SALE_TAX\",\"rules\":[{\"compute\":\"PERCENT\",\"value\":0,"
                    + "\"base\":\"PRODUCT_PLUS_SHIP\"}]}"))
        .isNull();
  }
}
