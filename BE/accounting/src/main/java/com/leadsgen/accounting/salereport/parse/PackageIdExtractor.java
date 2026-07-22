package com.leadsgen.accounting.salereport.parse;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.web.multipart.MultipartFile;

/**
 * Đọc file Excel (.xlsx, .xls) hoặc CSV để trích xuất danh sách Package ID từ cột "PackageID".
 * Tự động tìm cột PackageID (hoặc Package ID, package_id), gom nhóm và bỏ trùng lặp.
 */
public final class PackageIdExtractor {

  private PackageIdExtractor() {}

  public static List<String> extract(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new BusinessException(ErrorCode.VALIDATION_ERROR, "File import không được rỗng.");
    }
    String filename = file.getOriginalFilename() != null ? file.getOriginalFilename().toLowerCase() : "";
    try {
      byte[] bytes = file.getBytes();
      if (isXlsxOrXls(bytes, filename)) {
        return extractFromExcel(bytes);
      } else {
        return extractFromCsv(bytes);
      }
    } catch (BusinessException e) {
      throw e;
    } catch (Exception e) {
      throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Không đọc được file import: " + e.getMessage());
    }
  }

  private static boolean isXlsxOrXls(byte[] bytes, String filename) {
    if (filename.endsWith(".xlsx") || filename.endsWith(".xls")) {
      return true;
    }
    return bytes != null && bytes.length >= 4 && bytes[0] == 0x50 && bytes[1] == 0x4B;
  }

  private static List<String> extractFromExcel(byte[] bytes) throws Exception {
    Set<String> packageIds = new LinkedHashSet<>();
    DataFormatter formatter = new DataFormatter();
    try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(bytes))) {
      FormulaEvaluator evaluator = wb.getCreationHelper().createFormulaEvaluator();
      Sheet sheet = wb.getSheetAt(0);
      if (sheet.getPhysicalNumberOfRows() == 0) {
        throw new BusinessException(ErrorCode.VALIDATION_ERROR, "Sheet rỗng.");
      }

      Row headerRow = sheet.getRow(sheet.getFirstRowNum());
      if (headerRow == null) {
        throw new BusinessException(ErrorCode.VALIDATION_ERROR, "File không có dòng tiêu đề.");
      }

      int targetCol = findPackageIdCol(headerRow, formatter, evaluator);
      int startRowNum = headerRow.getRowNum() + 1;

      for (int i = startRowNum; i <= sheet.getLastRowNum(); i++) {
        Row row = sheet.getRow(i);
        if (row == null) {
          continue;
        }
        Cell cell = row.getCell(targetCol, Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
        if (cell != null) {
          String val = formatCell(formatter, evaluator, cell);
          if (!val.isBlank()) {
            packageIds.add(val.trim());
          }
        }
      }
    }

    if (packageIds.isEmpty()) {
      throw new BusinessException(ErrorCode.VALIDATION_ERROR, "File không chứa Package ID nào hợp lệ.");
    }
    return new ArrayList<>(packageIds);
  }

  private static int findPackageIdCol(Row headerRow, DataFormatter formatter, FormulaEvaluator evaluator) {
    for (Cell cell : headerRow) {
      String name = formatCell(formatter, evaluator, cell);
      if (isPackageIdHeader(name)) {
        return cell.getColumnIndex();
      }
    }
    // Fallback về cột 0 nếu tiêu đề đầu tiên không match
    return 0;
  }

  private static boolean isPackageIdHeader(String header) {
    if (header == null) {
      return false;
    }
    String normalized = header.toLowerCase().replaceAll("[^a-z0-9]", "");
    return normalized.contains("packageid") || normalized.contains("package");
  }

  private static String formatCell(DataFormatter formatter, FormulaEvaluator evaluator, Cell cell) {
    try {
      return formatter.formatCellValue(cell, evaluator).trim();
    } catch (RuntimeException e) {
      return formatter.formatCellValue(cell).trim();
    }
  }

  private static List<String> extractFromCsv(byte[] bytes) throws Exception {
    Set<String> packageIds = new LinkedHashSet<>();
    try (Reader reader = new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8);
        CSVParser parser = CSVFormat.DEFAULT.builder().setIgnoreHeaderCase(true).setTrim(true).build().parse(reader)) {

      List<CSVRecord> records = parser.getRecords();
      if (records.isEmpty()) {
        throw new BusinessException(ErrorCode.VALIDATION_ERROR, "File CSV rỗng.");
      }

      CSVRecord headerRecord = records.get(0);
      int targetCol = 0;
      for (int i = 0; i < headerRecord.size(); i++) {
        if (isPackageIdHeader(headerRecord.get(i))) {
          targetCol = i;
          break;
        }
      }

      for (int r = 1; r < records.size(); r++) {
        CSVRecord rec = records.get(r);
        if (targetCol < rec.size()) {
          String val = rec.get(targetCol);
          if (val != null && !val.isBlank()) {
            packageIds.add(val.trim());
          }
        }
      }
    }

    if (packageIds.isEmpty()) {
      throw new BusinessException(ErrorCode.VALIDATION_ERROR, "File CSV không chứa Package ID nào hợp lệ.");
    }
    return new ArrayList<>(packageIds);
  }
}
