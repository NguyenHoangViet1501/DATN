package com.leadsgen.accounting.pricing.supplier.ship.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadsgen.accounting.pricing.exception.PriceImportException;
import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * File giá ship theo cân (mẫu Rocky): HÀNG 1 chỉ là tên khối giá nên bỏ hẳn, header là HÀNG 2, mỗi
 * cột sau Product là một bậc trần cân theo gram.
 */
class SupplierShipWeightParserTest {

  private static final String HEADER =
      "Standard shipping fee (USD),,,Standard shipping fee Update (USD),,,\n"
          + "Country,Code/Weight (gr),Product,249,499,749,Note 7.8.26\n";

  private final SupplierShipWeightParser parser = new SupplierShipWeightParser();

  private List<ParsedShipWeightRow> parse(String body) {
    return parser.parse(new StringReader(HEADER + body));
  }

  @Test
  void đọcTừHàng2_mỗiCộtLàMộtBậcCân() {
    ParsedShipWeightRow row = parse("Germany,DE,All,$4.92 ,$5.13 ,$6.00 ,ghi chú\n").get(0);

    assertThat(row.destCountry()).isEqualTo("DE");
    assertThat(row.countryLabel()).isEqualTo("Germany");
    assertThat(row.productGroup()).isEqualTo("ALL");
    // Cột Note KHÔNG được coi là bậc (tên cột không phải số).
    assertThat(row.prices())
        .containsExactly(
            org.assertj.core.api.Assertions.entry(249, new java.math.BigDecimal("4.92")),
            org.assertj.core.api.Assertions.entry(499, new java.math.BigDecimal("5.13")),
            org.assertj.core.api.Assertions.entry(749, new java.math.BigDecimal("6.00")));
  }

  /** Ô trống = xưởng KHÔNG nhận cân đó → không sinh bậc (khác hẳn với lưu giá 0). */
  @Test
  void ôTrống_khôngSinhBậc() {
    ParsedShipWeightRow row = parse("Cyprus,CY,All,$5.60 ,,Na,\n").get(0);

    assertThat(row.prices()).containsOnlyKeys(249);
  }

  @Test
  void mộtNướcNhiềuNhómSảnPhẩm_ravaiDòngRiêng() {
    List<ParsedShipWeightRow> rows =
        parse(
            "United Kingdom,GB,Poster,$6.50 ,$7.69 ,$8.65 ,\n"
                + "Great Britain,GB,Other Products,$5.27 ,$7.69 ,$8.65 ,\n");

    assertThat(rows).hasSize(2);
    assertThat(rows.get(0).productGroup()).isEqualTo("POSTER");
    assertThat(rows.get(1).productGroup()).isEqualTo("OTHER_PRODUCTS");
    // Cùng mã GB dù file ghi 2 tên nước khác nhau → nhận theo CODE, không theo tên.
    assertThat(rows).allMatch(r -> "GB".equals(r.destCountry()));
  }

  /** Đuôi file có dòng nhãn khổ poster ("18x12" | "Poster - Landscape 3:2 (EU)") → bỏ. */
  @Test
  void dòngRácKhôngCóMãIso2_bỏQua() {
    List<ParsedShipWeightRow> rows =
        parse(
            "Germany,DE,All,$4.92 ,$5.13 ,$6.00 ,\n"
                + "18x12,Poster - Landscape 3:2 (EU),,,,,\n"
                + "Luxembourg,,,,,,\n");

    assertThat(rows).hasSize(1);
    assertThat(rows.get(0).destCountry()).isEqualTo("DE");
  }

  @Test
  void giáLạ_bỏÔĐóChứKhôngChặnCảFile() {
    ParsedShipWeightRow row = parse("Poland,PL,All,$4.38 ,liên hệ,$4.90 ,\n").get(0);

    assertThat(row.prices()).containsOnlyKeys(249, 749);
  }

  /**
   * File Textildruck khai HAI cột cùng trần "1,000" (cột cuối khối bước 100g và cột đầu khối bước
   * 1kg) với giá khác nhau → giữ cột ĐẦU, đúng như bảng đang chạy ở hệ thống nguồn.
   */
  @Test
  void trầnCânLặpỞHaiCột_giữCộtĐầu() {
    List<ParsedShipWeightRow> rows =
        parser.parse(
            new StringReader(
                "DHL International (USD),,,\n"
                    + "Country,Code,Product,900,1000,1000,2000\n"
                    + "Belgium,BE,All,$9.35 ,$9.59 ,$8.46 ,$8.89 \n"));

    assertThat(rows.get(0).prices())
        .containsEntry(900, new java.math.BigDecimal("9.35"))
        .containsEntry(1000, new java.math.BigDecimal("9.59")) // cột đầu, KHÔNG phải 8.46
        .containsEntry(2000, new java.math.BigDecimal("8.89"));
  }

  @Test
  void headerKhôngCóCộtBậc_báoLỗiRõ() {
    assertThatThrownBy(
            () ->
                parser.parse(
                    new StringReader(
                        "Standard shipping fee\nCountry,Code,Product,Note\nGermany,DE,All,x\n")))
        .isInstanceOf(PriceImportException.class)
        .hasMessageContaining("bậc cân");
  }

  @Test
  void fileChỉCóHeader_báoLỗi() {
    assertThatThrownBy(() -> parser.parse(new StringReader(HEADER)))
        .isInstanceOf(PriceImportException.class);
  }
}
