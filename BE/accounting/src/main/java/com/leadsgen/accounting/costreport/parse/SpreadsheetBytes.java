package com.leadsgen.accounting.costreport.parse;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

/**
 * Chuẩn hoá file bảng tính đầu vào của đối soát giá vốn về VĂN BẢN CSV để parser (đọc theo
 * CSVFormat) dùng chung cho cả CSV lẫn XLSX. File XLSX (magic ZIP "PK\03\04") → đọc sheet đầu bằng
 * Apache POI rồi in lại CSV (escape chuẩn qua CSVPrinter); file CSV → decode UTF-8 tolerant (byte
 * hỏng → U+FFFD, không ném). Thuộc riêng module costreport — KHÔNG dùng chung với đối soát doanh
 * thu.
 */
public final class SpreadsheetBytes {

  private SpreadsheetBytes() {}

  /** true nếu byte mở đầu là magic ZIP của OOXML (.xlsx). */
  private static boolean isXlsx(byte[] content) {
    return content != null
        && content.length >= 4
        && content[0] == 0x50
        && content[1] == 0x4B
        && content[2] == 0x03
        && content[3] == 0x04;
  }

  /** Dữ liệu 1 sheet sau khi chuyển về CSV text. */
  public record SheetData(String sheetName, String csvContent) {}

  /**
   * Trả về nội dung CSV (text). XLSX → convert sheet đầu sang CSV; còn lại decode UTF-8. Lỗi đọc
   * XLSX ném {@link IllegalStateException} cho caller bọc thành lỗi nghiệp vụ thân thiện.
   */
  public static String toCsv(byte[] content) {
    List<SheetData> sheets = toCsvSheets(content);
    return sheets.isEmpty() ? "" : sheets.get(0).csvContent();
  }

  /**
   * Trả về danh sách tất cả các sheet trong file XLSX dưới dạng CSV text kèm tên sheet. File CSV →
   * trả 1 phần tử với tên mặc định "Sheet1".
   */
  public static List<SheetData> toCsvSheets(byte[] content) {
    if (!isXlsx(content)) {
      return List.of(new SheetData("Sheet1", new String(content, StandardCharsets.UTF_8)));
    }
    DataFormatter formatter = new DataFormatter();
    List<SheetData> result = new ArrayList<>();
    try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(content))) {
      FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
      for (int i = 0; i < wb.getNumberOfSheets(); i++) {
        Sheet sheet = wb.getSheetAt(i);
        if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
          continue;
        }
        StringWriter sw = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(sw, CSVFormat.DEFAULT)) {
          int lastCol = maxColumns(sheet);
          for (Row row : sheet) {
            for (int c = 0; c < lastCol; c++) {
              Cell cell = row.getCell(c, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
              printer.print(cell == null ? "" : formatCell(formatter, evaluator, cell));
            }
            printer.println();
          }
        }
        String csvText = sw.toString();
        if (!csvText.isBlank()) {
          result.add(new SheetData(sheet.getSheetName(), csvText));
        }
      }
    } catch (IOException e) {
      throw new IllegalStateException("Khong doc duoc file xlsx.", e);
    }
    if (result.isEmpty()) {
      return List.of(new SheetData("Sheet1", ""));
    }
    return result;
  }

  /**
   * Format 1 ô: evaluate cong thuc → gia tri. Cong thuc POI khong danh gia duoc (vd ham chua ho tro)
   * → fallback ve format khong evaluate de khong lam hong ca file.
   */
  private static String formatCell(
      DataFormatter formatter, FormulaEvaluator evaluator, Cell cell) {
    try {
      return formatter.formatCellValue(cell, evaluator).trim();
    } catch (RuntimeException e) {
      return formatter.formatCellValue(cell).trim();
    }
  }

  /** Số cột rộng nhất trong sheet (để in CSV đều cột, tránh lệch header). */
  private static int maxColumns(Sheet sheet) {
    int max = 0;
    for (Row row : sheet) {
      max = Math.max(max, row.getLastCellNum());
    }
    return Math.max(max, 0);
  }
}
