package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.dto.CheckDetailRow;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * Sinh file .xlsx "Check detail" có MÀU đúng layout kế toán: header vàng (2 cột CMS &amp; cột đỏ tô
 * đỏ), cột "Tổng paid"/"Seller Profit" nền xanh, hàng TỔNG (vàng) ngay dưới header. Cột tiền định
 * dạng #,##0.00; cột Payment Date dd/MM/yyyy HH:mm.
 */
final class CheckDetailXlsxWriter {

  private CheckDetailXlsxWriter() {}

  private static final String[] HEADERS = {
    "Order ID",
    "Seller ID",
    "Buyer Paid tự tính",
    "Buyer Paid thực tế",
    "CL (chỉ ps các đơn plf V3)",
    "Phí cổng thanh toán",
    "Trasaction fee (trả sau với seller tt qua cổng seller)",
    "Tổng paid tự tính đã bao gồm fee",
    "Buyer Paid CMS",
    "Chênh lệch buyer paid tự tính - buyer paid cms",
    "Note",
    "Seller Profit tự tính",
    "Payment Date",
    "sup",
    "",
    "scanlabel",
    "Discount",
    "Tổng Buyer Paid (report)"
  };

  // Cột tiền (để tô định dạng số + tính tổng). Cột phí (5,6) & seller profit (11) để trống.
  private static final int C_SELF = 2;
  private static final int C_ACTUAL = 3;
  private static final int C_CL = 4;
  private static final int C_TOTAL_FEE = 7;
  private static final int C_CMS = 8;
  private static final int C_DIFF = 9;
  private static final int C_NOTE = 10;
  private static final int C_PAYMENT = 12;
  private static final int C_SUP = 13;
  private static final int C_RED = 14;
  private static final int C_SCAN = 15;
  private static final int C_DISCOUNT = 16;
  private static final int C_REPORT = 17;
  private static final int[] MONEY_COLS = {
    C_SELF, C_ACTUAL, C_CL, C_TOTAL_FEE, C_CMS, C_DIFF, C_RED, C_SCAN, C_DISCOUNT, C_REPORT
  };

  static byte[] build(List<CheckDetailRow> rows) {
    try (Workbook wb = new XSSFWorkbook();
        ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
      Sheet sheet = wb.createSheet("Check detail");
      Styles s = new Styles(wb);

      writeHeader(sheet, s);
      writeTotalRow(sheet, s, rows);
      int r = 2;
      for (CheckDetailRow row : rows) {
        writeDataRow(sheet.createRow(r++), s, row);
      }

      sheet.createFreezePane(2, 2); // ghim 2 cột (Order/Seller) + 2 hàng (header + tổng)
      setWidths(sheet);
      wb.write(bos);
      return bos.toByteArray();
    } catch (IOException e) {
      throw new IllegalStateException("Không tạo được file Excel Check detail", e);
    }
  }

  private static void writeHeader(Sheet sheet, Styles s) {
    Row h = sheet.createRow(0);
    h.setHeightInPoints(42);
    for (int c = 0; c < HEADERS.length; c++) {
      Cell cell = h.createCell(c);
      cell.setCellValue(HEADERS[c]);
      cell.setCellStyle(c == C_ACTUAL || c == C_CMS || c == C_RED ? s.headerRed : s.headerYellow);
    }
  }

  private static void writeTotalRow(Sheet sheet, Styles s, List<CheckDetailRow> rows) {
    Row t = sheet.createRow(1);
    for (int c = 0; c < HEADERS.length; c++) {
      t.createCell(c).setCellStyle(s.totalEmpty);
    }
    for (int col : MONEY_COLS) {
      t.getCell(col).setCellValue(sumCol(rows, col).doubleValue());
      t.getCell(col).setCellStyle(s.totalMoney);
    }
  }

  private static void writeDataRow(Row row, Styles s, CheckDetailRow d) {
    text(row, 0, d.orderId(), s.bodyText);
    text(row, 1, d.sellerId(), s.bodyText);
    money(row, C_SELF, d.buyerPaidSelf(), s.money);
    money(row, C_ACTUAL, d.buyerPaidActual(), s.money);
    money(row, C_CL, d.cl(), s.money);
    blank(row, 5, s.money); // Phí cổng thanh toán
    blank(row, 6, s.money); // Trasaction fee
    money(row, C_TOTAL_FEE, d.totalSelfWithFee(), s.moneyGreen);
    money(row, C_CMS, d.buyerPaidCms(), s.money);
    money(row, C_DIFF, d.diffSelfCms(), s.money);
    text(row, C_NOTE, d.note(), s.bodyText);
    blank(row, 11, s.bodyGreen); // Seller Profit tự tính
    Cell pay = row.createCell(C_PAYMENT);
    if (d.paymentDate() != null) {
      pay.setCellValue(d.paymentDate());
    }
    pay.setCellStyle(s.date);
    text(row, C_SUP, d.sup(), s.bodyText);
    money(row, C_RED, d.buyerPaidSelf(), s.money); // cột đỏ = buyer paid tự tính
    money(row, C_SCAN, d.scanlabel(), s.money);
    money(row, C_DISCOUNT, d.discount(), s.money);
    money(row, C_REPORT, d.sellerPaidReport(), s.money);
  }

  private static BigDecimal sumCol(List<CheckDetailRow> rows, int col) {
    BigDecimal sum = BigDecimal.ZERO;
    for (CheckDetailRow d : rows) {
      BigDecimal v = valueOf(d, col);
      if (v != null) {
        sum = sum.add(v);
      }
    }
    return sum;
  }

  private static BigDecimal valueOf(CheckDetailRow d, int col) {
    return switch (col) {
      case C_SELF -> d.buyerPaidSelf();
      case C_ACTUAL -> d.buyerPaidActual();
      case C_CL -> d.cl();
      case C_TOTAL_FEE -> d.totalSelfWithFee();
      case C_CMS -> d.buyerPaidCms();
      case C_DIFF -> d.diffSelfCms();
      case C_RED -> d.buyerPaidSelf();
      case C_SCAN -> d.scanlabel();
      case C_DISCOUNT -> d.discount();
      case C_REPORT -> d.sellerPaidReport();
      default -> null;
    };
  }

  private static void text(Row row, int col, String v, CellStyle style) {
    Cell cell = row.createCell(col);
    if (v != null) {
      cell.setCellValue(v);
    }
    cell.setCellStyle(style);
  }

  private static void money(Row row, int col, BigDecimal v, CellStyle style) {
    Cell cell = row.createCell(col);
    if (v != null) {
      cell.setCellValue(v.doubleValue());
    }
    cell.setCellStyle(style);
  }

  private static void blank(Row row, int col, CellStyle style) {
    row.createCell(col).setCellStyle(style);
  }

  private static void setWidths(Sheet sheet) {
    int[] widths = {
      4600, 2800, 3600, 3600, 4200, 3600, 6800, 4600, 3600, 5200, 4600, 3600, 4200, 3600, 3600,
      3000, 3000, 4600
    };
    for (int c = 0; c < widths.length; c++) {
      sheet.setColumnWidth(c, widths[c]);
    }
  }

  /** Gom các style dùng lại (POI giới hạn số CellStyle/workbook → tạo 1 lần). */
  private static final class Styles {
    private final CellStyle headerYellow;
    private final CellStyle headerRed;
    private final CellStyle totalMoney;
    private final CellStyle totalEmpty;
    private final CellStyle money;
    private final CellStyle moneyGreen;
    private final CellStyle bodyText;
    private final CellStyle bodyGreen;
    private final CellStyle date;

    Styles(Workbook wb) {
      Font bold = wb.createFont();
      bold.setBold(true);
      Font boldWhite = wb.createFont();
      boldWhite.setBold(true);
      boldWhite.setColor(IndexedColors.WHITE.getIndex());

      headerYellow = header(wb, bold, IndexedColors.YELLOW);
      headerRed = header(wb, boldWhite, IndexedColors.RED);

      String moneyFmt = "#,##0.00";
      totalMoney = fill(wb, IndexedColors.YELLOW);
      totalMoney.setFont(bold);
      totalMoney.setDataFormat(wb.createDataFormat().getFormat(moneyFmt));
      totalEmpty = fill(wb, IndexedColors.YELLOW);

      money = bordered(wb);
      money.setDataFormat(wb.createDataFormat().getFormat(moneyFmt));
      moneyGreen = fill(wb, IndexedColors.LIGHT_GREEN);
      moneyGreen.setDataFormat(wb.createDataFormat().getFormat(moneyFmt));

      bodyText = bordered(wb);
      bodyText.setWrapText(true);
      bodyGreen = fill(wb, IndexedColors.LIGHT_GREEN);

      date = bordered(wb);
      date.setDataFormat(wb.createDataFormat().getFormat("dd/mm/yyyy hh:mm"));
    }

    private static CellStyle header(Workbook wb, Font font, IndexedColors color) {
      CellStyle st = fill(wb, color);
      st.setFont(font);
      st.setWrapText(true);
      st.setAlignment(HorizontalAlignment.CENTER);
      return st;
    }

    private static CellStyle fill(Workbook wb, IndexedColors color) {
      CellStyle st = bordered(wb);
      st.setFillForegroundColor(color.getIndex());
      st.setFillPattern(FillPatternType.SOLID_FOREGROUND);
      return st;
    }

    private static CellStyle bordered(Workbook wb) {
      CellStyle st = wb.createCellStyle();
      st.setBorderBottom(BorderStyle.THIN);
      st.setBorderTop(BorderStyle.THIN);
      st.setBorderLeft(BorderStyle.THIN);
      st.setBorderRight(BorderStyle.THIN);
      return st;
    }
  }
}
