package com.leadsgen.accounting.costreport.parse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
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

  @Test
  void parse_readsParenthesesAsNegativeWhenRowTotalIsNegative() {
    // Ô "($0.50)" chỉ cho biết ĐỘ LỚN. Total amount của dòng là -0.50 → ô đó phải hiểu là ÂM.
    String csv = "PackageID,Base cost,Shipping fee,Total amount\n" + "PKG1,,($0.50),-0.5\n";

    ParsedWorkshopRow row =
        parser.parse(csv.getBytes(StandardCharsets.UTF_8)).byPackage().get("PKG1");

    assertThat(row.shippingFee()).isEqualByComparingTo("-0.50");
    assertThat(row.totalAmount()).isEqualByComparingTo("-0.50");
  }

  @Test
  void parse_readsParenthesesAsPositiveWhenRowTotalIsPositive() {
    // Cùng cách ghi "($0.50)" nhưng Total amount dòng này là DƯƠNG (6.65 + 0.50) → ô đó là số
    // dương, chỉ là cách trình bày. Không được mặc định thấy ngoặc là âm.
    String csv = "PackageID,Base cost,Shipping fee,Total amount\n" + "PKG1,6.65,($0.50),7.15\n";

    ParsedWorkshopRow row =
        parser.parse(csv.getBytes(StandardCharsets.UTF_8)).byPackage().get("PKG1");

    assertThat(row.shippingFee()).isEqualByComparingTo("0.50");
    assertThat(row.totalAmount()).isEqualByComparingTo("7.15");
  }

  @Test
  void parse_resolvesSignPerColumnAgainstRowTotal() {
    // Nhiều ô cùng ghi trong ngoặc trên 1 dòng: chỉ tổ hợp base dương + tax âm mới ra Total amount
    // 9.00 → mỗi cột phải được quyết dấu riêng, không đánh đồng cả dòng.
    String csv =
        "PackageID,Base cost,Shipping fee,Label fee,Tax,Total amount\n"
            + "PKG1,($10.00),,,($1.00),9.00\n";

    ParsedWorkshopRow row =
        parser.parse(csv.getBytes(StandardCharsets.UTF_8)).byPackage().get("PKG1");

    assertThat(row.baseCost()).isEqualByComparingTo("10.00");
    assertThat(row.taxCost()).isEqualByComparingTo("-1.00");
  }

  @Test
  void parse_withoutRowTotalFallsBackToAccountingSign() {
    // Dòng thiếu Total amount → không có mốc đối chiếu, đành theo quy ước kế toán (ngoặc = âm).
    String csv = "PackageID,Base cost,Shipping fee\n" + "PKG1,5.00,($0.50)\n";

    ParsedWorkshopRow row =
        parser.parse(csv.getBytes(StandardCharsets.UTF_8)).byPackage().get("PKG1");

    assertThat(row.shippingFee()).isEqualByComparingTo("-0.50");
  }

  @Test
  void parse_subtractsAccountingNegativeShippingFeeFromPackageTotals() throws IOException {
    // File xưởng thật (SW 29.06-05.07) định dạng cột Shipping fee kiểu kế toán: ô âm được POI
    // render thành "($0.50)". Đối chiếu Total amount từng dòng cho ra dấu ÂM → phải TRỪ khỏi tổng
    // ship của package, và tổng ship phải khớp với Total amount.
    byte[] xlsx = xlsxWithAccountingShippingFee();

    ParsedWorkshopRow row = parser.parse(xlsx).byPackage().get("VID1");

    assertThat(row).isNotNull();
    assertThat(row.baseCost()).isEqualByComparingTo("8.55");
    // 4.75 + 0.38 − 0.50 − 0.04
    assertThat(row.shippingFee()).isEqualByComparingTo("4.59");
    assertThat(row.totalAmount()).isEqualByComparingTo("13.14");
  }

  /**
   * 1 package 4 dòng ship (2 dòng âm) với cột Shipping fee định dạng kế toán, cột Total amount là
   * CÔNG THỨC — tái hiện đúng cấu trúc file xưởng thật.
   */
  private static byte[] xlsxWithAccountingShippingFee() throws IOException {
    double[] shippingFees = {4.75, 0.38, -0.5, -0.04};
    try (Workbook wb = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Sheet sheet = wb.createSheet("Invoice");
      CellStyle accounting = wb.createCellStyle();
      accounting.setDataFormat(wb.createDataFormat().getFormat("$#,##0.00;[Red]($#,##0.00)"));
      String[] header = {"PackageID", "Base cost", "Shipping fee", "Total amount"};
      Row h = sheet.createRow(0);
      for (int i = 0; i < header.length; i++) {
        h.createCell(i).setCellValue(header[i]);
      }
      Row first = sheet.createRow(1);
      first.createCell(0).setCellValue("VID1");
      first.createCell(1).setCellValue(8.55);
      first.createCell(3).setCellFormula("B2+C2");
      for (int i = 0; i < shippingFees.length; i++) {
        int rowIndex = i + 2;
        Row r = sheet.createRow(rowIndex);
        r.createCell(0).setCellValue("VID1");
        Cell fee = r.createCell(2);
        fee.setCellValue(shippingFees[i]);
        fee.setCellStyle(accounting);
        r.createCell(3).setCellFormula("B%d+C%d".formatted(rowIndex + 1, rowIndex + 1));
      }
      wb.write(out);
      return out.toByteArray();
    }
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

  @Test
  void parse_readsBothInvoiceAndRefundSheets() throws IOException {
    byte[] xlsx;
    try (Workbook wb = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Sheet invSheet = wb.createSheet("Invoice");
      Row h1 = invSheet.createRow(0);
      h1.createCell(0).setCellValue("PackageID");
      h1.createCell(1).setCellValue("Base cost");
      h1.createCell(2).setCellValue("Total amount");
      Row d1 = invSheet.createRow(1);
      d1.createCell(0).setCellValue("PKG_INV");
      d1.createCell(1).setCellValue(10.00);
      d1.createCell(2).setCellValue(10.00);

      Sheet refSheet = wb.createSheet("Refund");
      Row h2 = refSheet.createRow(0);
      h2.createCell(0).setCellValue("PackageID");
      h2.createCell(1).setCellValue("Base cost");
      h2.createCell(2).setCellValue("Total amount");
      Row d2 = refSheet.createRow(1);
      d2.createCell(0).setCellValue("PKG_REF");
      d2.createCell(1).setCellValue(5.00);
      d2.createCell(2).setCellValue(5.00);

      wb.write(out);
      xlsx = out.toByteArray();
    }

    Map<String, ParsedWorkshopRow> out = parser.parse(xlsx).byPackage();

    assertThat(out).containsKeys("PKG_INV", "PKG_REF");
    assertThat(out.get("PKG_INV").isRefund()).isFalse();
    assertThat(out.get("PKG_REF").isRefund()).isTrue();
    assertThat(out.get("PKG_REF").baseCost()).isEqualByComparingTo("5.00");
    // Mỗi package chỉ có ở MỘT sheet → không phải ca "đã trả và refund".
    assertThat(out.get("PKG_INV").paidAndRefunded()).isFalse();
    assertThat(out.get("PKG_REF").paidAndRefunded()).isFalse();
  }

  @Test
  void parse_packageInBothSheets_keepsInvoiceAmountsAndFlagsPaidAndRefunded() throws IOException {
    // Đơn đã trả tiền (sheet Invoice) rồi được hoàn (sheet Refund). Cộng gộp 2 bên sẽ ra tổng xưởng
    // 10 + 5 = 15 → package báo LỆCH giả. Phải chỉ lấy số bên Invoice + gắn cờ để bỏ đối soát.
    byte[] xlsx;
    try (Workbook wb = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Sheet invSheet = wb.createSheet("Invoice");
      Row h1 = invSheet.createRow(0);
      h1.createCell(0).setCellValue("PackageID");
      h1.createCell(1).setCellValue("Base cost");
      h1.createCell(2).setCellValue("Total amount");
      h1.createCell(3).setCellValue("Invoice no.");
      Row d1 = invSheet.createRow(1);
      d1.createCell(0).setCellValue("PKG1");
      d1.createCell(1).setCellValue(10.00);
      d1.createCell(2).setCellValue(10.00);
      d1.createCell(3).setCellValue("TSC w30-26");

      Sheet refSheet = wb.createSheet("Refund");
      Row h2 = refSheet.createRow(0);
      h2.createCell(0).setCellValue("PackageID");
      h2.createCell(1).setCellValue("Base cost");
      h2.createCell(2).setCellValue("Total amount");
      Row d2 = refSheet.createRow(1);
      d2.createCell(0).setCellValue("PKG1");
      d2.createCell(1).setCellValue(5.00);
      d2.createCell(2).setCellValue(5.00);

      wb.write(out);
      xlsx = out.toByteArray();
    }

    ParsedWorkshopRow row = parser.parse(xlsx).byPackage().get("PKG1");

    assertThat(row.paidAndRefunded()).isTrue();
    assertThat(row.isRefund()).isTrue();
    // Số tiền = số của sheet Invoice, KHÔNG cộng dòng refund.
    assertThat(row.baseCost()).isEqualByComparingTo("10.00");
    assertThat(row.totalAmount()).isEqualByComparingTo("10.00");
    assertThat(row.invoiceNo()).isEqualTo("TSC w30-26");
  }

  @Test
  void parse_readsInvoiceFromRefundSheetColumnNamedInvoiceRefundNo() throws IOException {
    // Template thật của xưởng: sheet Invoice đặt "Invoice no.", sheet Refund đặt
    // "Invoice refund no." → trước đây package chỉ có ở sheet Refund mất sạch số hoá đơn.
    byte[] xlsx;
    try (Workbook wb = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Sheet inv = wb.createSheet("Invoice");
      Row h1 = inv.createRow(0);
      h1.createCell(0).setCellValue("PackageID");
      h1.createCell(1).setCellValue("Base cost");
      h1.createCell(2).setCellValue("Partner");
      h1.createCell(3).setCellValue("Invoice no.");
      Row d1 = inv.createRow(1);
      d1.createCell(0).setCellValue("PKG_INV");
      d1.createCell(1).setCellValue(10.00);
      d1.createCell(2).setCellValue("Swift POD");
      d1.createCell(3).setCellValue("TSC w32-26");

      Sheet ref = wb.createSheet("Refund");
      Row h2 = ref.createRow(0);
      h2.createCell(0).setCellValue("PackageID");
      h2.createCell(1).setCellValue("Base cost");
      h2.createCell(2).setCellValue("Partner");
      h2.createCell(3).setCellValue("Invoice refund no.");
      Row d2 = ref.createRow(1);
      d2.createCell(0).setCellValue("PKG_REF");
      d2.createCell(1).setCellValue(5.00);
      d2.createCell(2).setCellValue("TSC");
      d2.createCell(3).setCellValue("TSC w32-26");
      wb.write(out);
      xlsx = out.toByteArray();
    }

    Map<String, ParsedWorkshopRow> out = parser.parse(xlsx).byPackage();

    assertThat(out.get("PKG_REF").invoiceNo()).isEqualTo("TSC w32-26");
    assertThat(out.get("PKG_REF").partner()).isEqualTo("TSC");
    assertThat(out.get("PKG_REF").isRefund()).isTrue();
    // Sheet Invoice vẫn đọc theo tên cũ.
    assertThat(out.get("PKG_INV").invoiceNo()).isEqualTo("TSC w32-26");
  }

  @Test
  void parse_toleratesInvoiceHeaderSpellingDrift() throws IOException {
    // "Invoice No" thiếu dấu chấm: chuẩn hoá tên cột nên vẫn khớp, không im lặng trả rỗng.
    byte[] xlsx;
    try (Workbook wb = new XSSFWorkbook();
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      Sheet ref = wb.createSheet("Refund");
      Row h = ref.createRow(0);
      h.createCell(0).setCellValue("PackageID");
      h.createCell(1).setCellValue("Base cost");
      h.createCell(2).setCellValue("Invoice No");
      Row d = ref.createRow(1);
      d.createCell(0).setCellValue("PKG_REF");
      d.createCell(1).setCellValue(5.00);
      d.createCell(2).setCellValue("TSC w32-26");
      wb.write(out);
      xlsx = out.toByteArray();
    }

    assertThat(parser.parse(xlsx).byPackage().get("PKG_REF").invoiceNo()).isEqualTo("TSC w32-26");
  }
}
