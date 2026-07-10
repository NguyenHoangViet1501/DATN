package com.leadsgen.accounting.costreport.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class WorkshopCostParserTest {

  private final WorkshopCostParser parser = new WorkshopCostParser();

  @Test
  void parse_mapsByPackageIdWithSelectedColumns() {
    String csv =
        "PackageID,SUP SKU,Base cost,Shipping fee,Label fee,Tax,Total amount,Invoice no.,Partner\n"
            + "PKG1,001-004-005,6.65,1.20,0,0,7.85,TSC w22-26,TSC\n";

    Map<String, ParsedWorkshopRow> out =
        parser.parse(csv.getBytes(StandardCharsets.UTF_8)).byPackage();

    assertThat(out).containsOnlyKeys("PKG1");
    ParsedWorkshopRow row = out.get("PKG1");
    assertThat(row.partner()).isEqualTo("TSC");
    assertThat(row.baseCost()).isEqualByComparingTo("6.65");
    assertThat(row.shippingFee()).isEqualByComparingTo("1.20");
    assertThat(row.totalAmount()).isEqualByComparingTo("7.85");
    assertThat(row.invoiceNo()).isEqualTo("TSC w22-26");
  }

  @Test
  void parse_skipsRowsMissingPackageIdAndSumsSamePackage() {
    String csv =
        "PackageID,Base cost,Partner\n" + "PKG1,5.00,TSC\n" + ",9.99,GM\n" + "PKG1,7.00,GM\n";

    Map<String, ParsedWorkshopRow> out =
        parser.parse(csv.getBytes(StandardCharsets.UTF_8)).byPackage();

    assertThat(out).containsOnlyKeys("PKG1");
    // 2 dòng cùng PKG1 → cộng tổng base (5.00 + 7.00); Partner giữ giá trị đầu (TSC).
    assertThat(out.get("PKG1").baseCost()).isEqualByComparingTo("12.00");
    assertThat(out.get("PKG1").partner()).isEqualTo("TSC");
  }

  @Test
  void parse_flagsSamePackageWithDifferentInvoice() {
    String csv =
        "PackageID,Base cost,Invoice no.\n"
            + "PKG1,5.00,INV-A\n"
            + "PKG1,5.00,INV-B\n"
            + "PKG2,3.00,INV-C\n";

    ParsedWorkshopSheet sheet = parser.parse(csv.getBytes(StandardCharsets.UTF_8));

    // PKG1 có 2 invoice khác nhau → conflict; PKG2 không.
    assertThat(sheet.conflictInvoices()).containsOnlyKeys("PKG1");
    assertThat(sheet.conflictInvoices().get("PKG1")).containsExactly("INV-A", "INV-B");
    // Vẫn giữ dòng đầu để áp giá.
    assertThat(sheet.byPackage().get("PKG1").invoiceNo()).isEqualTo("INV-A");
  }

  @Test
  void parse_readsXlsxSameAsCsv() throws IOException {
    byte[] xlsx =
        xlsx(
            new String[] {
              "PackageID",
              "SUP SKU",
              "Base cost",
              "Shipping fee",
              "Total amount",
              "Invoice no.",
              "Partner"
            },
            new String[] {"PKG1", "001-004-005", "6.65", "1.20", "7.85", "TSC w22-26", "TSC"});

    Map<String, ParsedWorkshopRow> out = parser.parse(xlsx).byPackage();

    ParsedWorkshopRow row = out.get("PKG1");
    assertThat(row).isNotNull();
    assertThat(row.partner()).isEqualTo("TSC");
    assertThat(row.baseCost()).isEqualByComparingTo("6.65");
    assertThat(row.shippingFee()).isEqualByComparingTo("1.20");
    assertThat(row.totalAmount()).isEqualByComparingTo("7.85");
    assertThat(row.invoiceNo()).isEqualTo("TSC w22-26");
  }

  /** Tạo file .xlsx 1 sheet (header + 1 dòng) để test parser nhận cả CSV lẫn XLSX. */
  private static byte[] xlsx(String[] header, String[] data) throws IOException {
    try (Workbook wb = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Sheet sheet = wb.createSheet("Sheet1");
      Row h = sheet.createRow(0);
      for (int i = 0; i < header.length; i++) {
        h.createCell(i).setCellValue(header[i]);
      }
      Row d = sheet.createRow(1);
      for (int i = 0; i < data.length; i++) {
        d.createCell(i).setCellValue(data[i]);
      }
      wb.write(out);
      return out.toByteArray();
    }
  }

  @Test
  void parse_rejectsFileWithoutPackageId() {
    String csv = "Base cost,Partner\n5.00,TSC\n";

    assertThatThrownBy(() -> parser.parse(csv.getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(CostReportImportException.class)
        .hasMessageContaining("PackageID");
  }
}
