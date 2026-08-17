package com.leadsgen.accounting.salereport.parse;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AdditionalServiceParserTest {

  @Test
  void tachTenDichVu_thanhKeyKhopBangGia() {
    assertThat(
            AdditionalServiceParser.parseKeys(
                "Packing Slip,Gift Message,Sticker 2x2,Sticker 3x3,Sticker 3x4"))
        .containsExactly(
            "PACKING_SLIP", "GIFT_MESSAGE", "STICKER_2X2", "STICKER_3X3", "STICKER_3X4");
  }

  @Test
  void boQuaProactive_vaCacAddonCoLuatRieng() {
    // ProActive đã có cờ SCAN_LABEL (đọc cả 2 cột, chỉ 1 cờ) → không sinh key ở đây, nếu sinh thì
    // đơn ghi ProActive ở cả SCANLABEL lẫn S_ADDITIONAL_SERVICE sẽ bị thu phí 2 lần.
    assertThat(AdditionalServiceParser.parseKeys("Gift Message,ProActive Tracking"))
        .containsExactly("GIFT_MESSAGE");
    assertThat(AdditionalServiceParser.parseKeys("ProActive Tracking")).isEmpty();
    assertThat(AdditionalServiceParser.parseKeys("order_with_label")).isEmpty();
    assertThat(AdditionalServiceParser.parseKeys("scan_label")).isEmpty();
  }

  @Test
  void quyNhanNgan_veDungKeyDaLuu_vaBoTrung() {
    assertThat(AdditionalServiceParser.parseKeys("On-demand Insert"))
        .containsExactly("ON_DEMAND_INSERT_PACK");
    assertThat(AdditionalServiceParser.parseKeys("On-demand Insert/Pack (pending phase 2)"))
        .containsExactly("ON_DEMAND_INSERT_PACK");
    assertThat(AdditionalServiceParser.parseKeys("Gift Message, gift message"))
        .containsExactly("GIFT_MESSAGE");
  }

  @Test
  void giaTriRong_hoacKhongPhaiTenDichVu_traVeRong() {
    assertThat(AdditionalServiceParser.parseKeys(null)).isEmpty();
    assertThat(AdditionalServiceParser.parseKeys("")).isEmpty();
    assertThat(AdditionalServiceParser.parseKeys("[]")).isEmpty();
    assertThat(AdditionalServiceParser.parseKeys(" , ")).isEmpty();
  }
}
