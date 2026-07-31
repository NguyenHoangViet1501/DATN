package com.leadsgen.accounting.costreport;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Tên file CSV xuất ra phải kèm TÊN KỲ để tải nhiều kỳ vẫn phân biệt được. */
class CostCsvFileNameTest {

  @Test
  void of_appendsPeriodNameAfterStatusSuffix() {
    assertThat(CostCsvFileName.of("MISMATCH", "OP T6.csv"))
        .isEqualTo("doi-soat-gia-von-lech-OP T6.csv");
    assertThat(CostCsvFileName.of("MATCHED", "OP T6.csv"))
        .isEqualTo("doi-soat-gia-von-khop-OP T6.csv");
    assertThat(CostCsvFileName.of(null, "OP T6.csv"))
        .isEqualTo("doi-soat-gia-von-tat-ca-OP T6.csv");
  }

  @Test
  void of_stripsExistingSpreadsheetExtension() {
    // Tên kỳ mặc định lấy theo tên file import nên hay có sẵn đuôi — không để thành ".csv.csv".
    assertThat(CostCsvFileName.of("MISMATCH", "SW 29.06-05.07.xlsx"))
        .isEqualTo("doi-soat-gia-von-lech-SW 29.06-05.07.csv");
  }

  @Test
  void of_dropsCharactersForbiddenInFileNames() {
    assertThat(CostCsvFileName.of(null, "Kỳ 6/2026: đợt <1>"))
        .isEqualTo("doi-soat-gia-von-tat-ca-Kỳ 6 2026 đợt 1.csv");
  }

  @Test
  void of_withoutPeriodName_keepsOldFormat() {
    assertThat(CostCsvFileName.of("MISMATCH", null)).isEqualTo("doi-soat-gia-von-lech.csv");
    assertThat(CostCsvFileName.of("MISMATCH", "   ")).isEqualTo("doi-soat-gia-von-lech.csv");
  }

  @Test
  void contentDisposition_carriesUtf8NameAndAsciiFallback() {
    String header = CostCsvFileName.contentDisposition("MISMATCH", "Kỳ tháng 6");

    // Bản ASCII bỏ dấu cho trình duyệt cũ...
    assertThat(header).contains("filename=\"doi-soat-gia-von-lech-Ky thang 6.csv\"");
    // ...và bản UTF-8 nguyên dấu (RFC 5987) cho trình duyệt hiện đại — FE ưu tiên đọc bản này.
    assertThat(header).contains("filename*=UTF-8''");
    assertThat(header).doesNotContain("+"); // khoảng trắng phải là %20, không phải dấu cộng
  }
}
