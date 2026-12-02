package com.leadsgen.accounting.reconciliation.calc;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CorrectionNotesTest {

  @Test
  void exported_uuTienGhiChuDong_khongCoThiLayGhiChuDon() {
    assertThat(CorrectionNotes.exported("dòng", "đơn")).isEqualTo("dòng");
    assertThat(CorrectionNotes.exported(null, "đơn")).isEqualTo("đơn");
    assertThat(CorrectionNotes.exported(null, null)).isNull();
  }

  @Test
  void changed_oTrongHoacGiongBanXuat_khongTinhLaSua() {
    assertThat(CorrectionNotes.changed(null, "remake")).isFalse();
    assertThat(CorrectionNotes.changed("  ", "remake")).isFalse();
    assertThat(CorrectionNotes.changed(" remake ", "remake")).isFalse();
  }

  @Test
  void changed_noiDungKhacHoacBanXuatTrong_tinhLaSua() {
    assertThat(CorrectionNotes.changed("remake - đã báo", "remake")).isTrue();
    assertThat(CorrectionNotes.changed("ghi chú mới", null)).isTrue();
  }

  @Test
  void mergeIntoOrder_khongLapPhanDaCo() {
    assertThat(CorrectionNotes.mergeIntoOrder(null, "mới")).isEqualTo("mới");
    // Ghi chú mới viết tiếp từ ghi chú cũ → thay.
    assertThat(CorrectionNotes.mergeIntoOrder("remake", "remake - đã báo"))
        .isEqualTo("remake - đã báo");
    // Ghi chú cũ đã chứa ghi chú mới → giữ.
    assertThat(CorrectionNotes.mergeIntoOrder("remake | ok", "ok")).isEqualTo("remake | ok");
    // Khác hẳn → nối.
    assertThat(CorrectionNotes.mergeIntoOrder("remake", "đã báo xưởng"))
        .isEqualTo("remake | đã báo xưởng");
  }

  @Test
  void withManualEditMark_ganMotLan() {
    assertThat(CorrectionNotes.withManualEditMark(null)).isEqualTo("đã sửa tay");
    assertThat(CorrectionNotes.withManualEditMark("remake")).isEqualTo("remake | đã sửa tay");
    assertThat(CorrectionNotes.withManualEditMark("remake | đã sửa tay"))
        .isEqualTo("remake | đã sửa tay");
  }

  @Test
  void ghiChuDaiQua255KyTu_biCat() {
    String longNote = "x".repeat(300);
    assertThat(CorrectionNotes.forLine(longNote)).hasSize(255);
    assertThat(CorrectionNotes.mergeIntoOrder("a", longNote)).hasSize(255);
  }
}
