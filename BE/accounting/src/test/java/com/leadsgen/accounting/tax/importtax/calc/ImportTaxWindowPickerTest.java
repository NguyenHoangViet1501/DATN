package com.leadsgen.accounting.tax.importtax.calc;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.tax.importtax.domain.VariantImportTax;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Chọn cửa sổ thuế nhập khẩu theo ngày — phải hiểu "áp dụng từ" y như bảng giá xưởng. */
class ImportTaxWindowPickerTest {

  private static VariantImportTax window(
      String variantId, String taxEu, LocalDate from, LocalDate to) {
    return VariantImportTax.builder()
        .variantId(variantId)
        .calcType("package")
        .taxEu(new BigDecimal(taxEu))
        .applyFrom(from.atStartOfDay())
        .applyTo(to == null ? null : to.atTime(LocalTime.MAX))
        .build();
  }

  private static final VariantImportTax CU =
      window("v1", "3.00", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));
  private static final VariantImportTax MOI =
      window("v1", "5.00", LocalDate.of(2026, 7, 11), null);

  @Test
  void trongCuaSoNao_layDungCuaSoDo() {
    assertThat(ImportTaxWindowPicker.pick(List.of(CU, MOI), LocalDateTime.of(2026, 7, 5, 9, 0)))
        .satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("3.00"));
    assertThat(ImportTaxWindowPicker.pick(List.of(CU, MOI), LocalDateTime.of(2026, 7, 20, 9, 0)))
        .satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("5.00"));
  }

  @Test
  void haiMocBienDeuThuocCuaSo() {
    // Ngày bắt đầu và ngày kết thúc đều nằm TRONG cửa sổ (bao gồm cả 2 mốc).
    assertThat(ImportTaxWindowPicker.pick(List.of(CU, MOI), LocalDateTime.of(2026, 7, 1, 0, 0)))
        .satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("3.00"));
    assertThat(ImportTaxWindowPicker.pick(List.of(CU, MOI), LocalDateTime.of(2026, 7, 10, 23, 59)))
        .satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("3.00"));
    assertThat(ImportTaxWindowPicker.pick(List.of(CU, MOI), LocalDateTime.of(2026, 7, 11, 0, 0)))
        .satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("5.00"));
  }

  @Test
  void truocMoiCuaSo_roiVeCuaSoNenDeKhongMatThue() {
    // Đơn cũ hơn mọi cửa sổ → dùng cửa sổ apply_from nhỏ nhất thay vì trả null (mất thuế).
    assertThat(ImportTaxWindowPicker.pick(List.of(CU, MOI), LocalDateTime.of(2026, 6, 1, 0, 0)))
        .satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("3.00"));
    assertThat(ImportTaxWindowPicker.pick(List.of(CU, MOI), null).getTaxEu())
        .isEqualByComparingTo("3.00");
  }

  @Test
  void ngayNamGiuaHaiCuaSoDong_khongCoCuaSoNaoKhop_roiVeNen() {
    VariantImportTax dong1 =
        window("v1", "3.00", LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 10));
    VariantImportTax dong2 =
        window("v1", "5.00", LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31));

    assertThat(ImportTaxWindowPicker.pick(List.of(dong1, dong2), LocalDateTime.of(2026, 7, 20, 0, 0)))
        .satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("3.00"));
  }

  @Test
  void pickStrict_truocMoiCuaSo_traNull_khongRoiVeNen() {
    // Trang tra cứu "thuế áp tại ngày X": xem 29/6 khi cửa sổ sớm nhất là 1/7 thì phải TRỐNG.
    // Đây là khác biệt cố ý với pick(): đối soát cần fallback để không mất thuế, tra cứu thì không.
    assertThat(ImportTaxWindowPicker.pickStrict(List.of(CU, MOI), LocalDateTime.of(2026, 6, 29, 0, 0)))
        .isNull();
    assertThat(ImportTaxWindowPicker.pickStrict(List.of(CU, MOI), null)).isNull();
  }

  @Test
  void pickStrict_trongCuaSo_layDungCuaSoDo() {
    assertThat(ImportTaxWindowPicker.pickStrict(List.of(CU, MOI), LocalDateTime.of(2026, 7, 5, 0, 0)))
        .satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("3.00"));
    assertThat(ImportTaxWindowPicker.pickStrict(List.of(CU, MOI), LocalDateTime.of(2026, 8, 14, 0, 0)))
        .satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("5.00"));
  }

  @Test
  void pickByVariant_ngayTruocMoiCuaSo_khongTraVariantNao() {
    assertThat(
            ImportTaxWindowPicker.pickByVariant(
                List.of(CU, MOI), LocalDateTime.of(2026, 6, 29, 23, 59)))
        .isEmpty();
  }

  @Test
  void rongHoacNull_traNull() {
    assertThat(ImportTaxWindowPicker.pick(List.of(), LocalDateTime.of(2026, 7, 5, 0, 0))).isNull();
    assertThat(ImportTaxWindowPicker.pick(null, LocalDateTime.of(2026, 7, 5, 0, 0))).isNull();
  }

  @Test
  void gomTheoVariant_moiVariantMotCuaSoThang() {
    VariantImportTax khac = window("v2", "9.00", LocalDate.of(2026, 7, 1), null);

    Map<String, VariantImportTax> out =
        ImportTaxWindowPicker.pickByVariant(
            List.of(CU, MOI, khac), LocalDateTime.of(2026, 7, 20, 0, 0));

    assertThat(out).hasSize(2);
    assertThat(out.get("v1")).satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("5.00"));
    assertThat(out.get("v2")).satisfies(w -> assertThat(w.getTaxEu()).isEqualByComparingTo("9.00"));
  }
}
