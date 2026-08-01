package com.leadsgen.accounting.costreport.parse;

import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/**
 * Parse file XƯỞNG trả về (template) cho đối soát giá vốn — đọc theo TÊN cột (không phụ thuộc thứ
 * tự). Cột bắt buộc: PackageID. Lấy thêm: Base cost, Shipping fee, Label fee, Tax, Total amount,
 * Invoice no., Partner. Trả map theo {@code PackageID} (khớp report). Dòng TRÙNG PackageID → CỘNG
 * TỔNG base/ship/label/tax/total (1 package nhiều item), Partner/Invoice giữ giá trị đầu; để so
 * tổng-xưởng-package với tổng-CMS-package.
 *
 * <p>Ô ghi trong ngoặc ({@code "($0.50)"}) được xác định dấu bằng cách đối chiếu {@code Total
 * amount} của cùng dòng — xem {@link WorkshopRowAmounts}. Nhờ vậy dòng phí ÂM (xưởng hoàn/điều
 * chỉnh phí ship) bị TRỪ khỏi tổng chứ không bị bỏ qua.
 */
@Component
public class WorkshopCostParser {

  /**
   * Parse file xưởng → {@link ParsedWorkshopSheet}: map PackageID → dòng (giữ dòng đầu khi trùng) +
   * danh sách PackageID trùng có ≥2 Invoice no. khác nhau. Thiếu cột PackageID → ném lỗi thân
   * thiện.
   */
  public ParsedWorkshopSheet parse(byte[] content) {
    List<SpreadsheetBytes.SheetData> sheets = toCsvSheets(content);
    Map<String, ParsedWorkshopRow> out = new LinkedHashMap<>();
    Map<String, Set<String>> invoicesByPackage = new LinkedHashMap<>();
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setAllowMissingColumnNames(true)
            .setIgnoreSurroundingSpaces(true)
            .setIgnoreHeaderCase(true)
            .setTrim(true)
            .build();
    Map<String, PkgAcc> accByPackage = new LinkedHashMap<>();
    boolean validSheetFound = false;

    for (SpreadsheetBytes.SheetData sheetData : sheets) {
      String text = sheetData.csvContent().replace("﻿", "");
      if (text.isBlank()) {
        continue;
      }
      boolean isRefundSheet = sheetData.sheetName().toLowerCase(Locale.ROOT).contains("refund");
      try (Reader reader = new StringReader(text);
          CSVParser parser = CSVParser.parse(reader, fmt)) {
        if (!hasHeader(parser.getHeaderMap(), "PackageID")) {
          continue; // Sheet không có cột PackageID → bỏ qua (vd sheet ghi chú/tóm tắt)
        }
        validSheetFound = true;
        for (CSVRecord rec : parser) {
          String packageId = g(rec, "PackageID");
          if (packageId.isEmpty()) {
            continue; // không có khóa → bỏ qua
          }
          String invoiceNo = nullIfEmpty(g(rec, "Invoice no."));
          WorkshopRowAmounts amounts =
              WorkshopRowAmounts.resolve(
                  packageId,
                  CostAmounts.read(g(rec, "Base cost")),
                  CostAmounts.read(g(rec, "Shipping fee")),
                  CostAmounts.read(g(rec, "Label fee")),
                  CostAmounts.read(g(rec, "Tax")),
                  CostAmounts.read(g(rec, "Total amount")));
          accByPackage
              .computeIfAbsent(packageId, PkgAcc::new)
              .add(nullIfEmpty(g(rec, "Partner")), amounts, invoiceNo, isRefundSheet);
          if (invoiceNo != null) {
            invoicesByPackage.computeIfAbsent(packageId, k -> new LinkedHashSet<>()).add(invoiceNo);
          }
        }
      } catch (IOException e) {
        throw new CostReportImportException("Không đọc được file xưởng (template).", e);
      }
    }

    if (!validSheetFound && !sheets.isEmpty()) {
      throw new CostReportImportException("File xưởng sai định dạng: thiếu cột bắt buộc PackageID.");
    }

    accByPackage.forEach((pkg, acc) -> out.put(pkg, acc.toRow()));
    Map<String, List<String>> conflictInvoices = new LinkedHashMap<>();
    invoicesByPackage.forEach(
        (pkg, invoices) -> {
          if (invoices.size() > 1) {
            conflictInvoices.put(pkg, new ArrayList<>(invoices));
          }
        });
    return new ParsedWorkshopSheet(out, conflictInvoices);
  }

  /** Chuẩn hoá CSV/XLSX → danh sách sheet CSV text. */
  private static List<SpreadsheetBytes.SheetData> toCsvSheets(byte[] content) {
    try {
      return SpreadsheetBytes.toCsvSheets(content);
    } catch (RuntimeException e) {
      throw new CostReportImportException("Không đọc được file xưởng (CSV/XLSX không hợp lệ).", e);
    }
  }

  private static void validateHeaders(CSVParser parser) {
    Map<String, Integer> headers = parser.getHeaderMap();
    if (!hasHeader(headers, "PackageID")) {
      throw new CostReportImportException(
          "File xưởng sai định dạng: thiếu cột bắt buộc PackageID.");
    }
  }

  private static boolean hasHeader(Map<String, Integer> headers, String expected) {
    if (headers == null) {
      return false;
    }
    String normalized = expected.toLowerCase(Locale.ROOT);
    return headers.keySet().stream()
        .anyMatch(h -> h != null && h.trim().toLowerCase(Locale.ROOT).equals(normalized));
  }

  private static String g(CSVRecord rec, String name) {
    if (!rec.isMapped(name)) {
      return "";
    }
    String v = rec.get(name);
    return v == null ? "" : v.trim();
  }

  private static String nullIfEmpty(String s) {
    return (s == null || s.isEmpty()) ? null : s;
  }

  /**
   * Bộ cộng dồn 1 package: cộng tổng base/ship/total; Partner/Invoice giữ giá trị đầu (khác null).
   */
  private static final class PkgAcc {
    private final String packageId;
    private String partner;
    private String invoiceNo;
    private BigDecimal baseCost;
    private BigDecimal shippingFee;
    private BigDecimal labelFee;
    private BigDecimal taxCost;
    private BigDecimal totalAmount;
    private boolean isRefund;

    PkgAcc(String packageId) {
      this.packageId = packageId;
    }

    void add(String partner, WorkshopRowAmounts amounts, String invoiceNo, boolean isRefund) {
      if (this.partner == null) {
        this.partner = partner;
      }
      if (this.invoiceNo == null) {
        this.invoiceNo = invoiceNo;
      }
      if (isRefund) {
        this.isRefund = true;
      }
      this.baseCost = addNullable(this.baseCost, amounts.baseCost());
      this.shippingFee = addNullable(this.shippingFee, amounts.shippingFee());
      this.labelFee = addNullable(this.labelFee, amounts.labelFee());
      this.taxCost = addNullable(this.taxCost, amounts.taxCost());
      this.totalAmount = addNullable(this.totalAmount, amounts.totalAmount());
    }

    ParsedWorkshopRow toRow() {
      return new ParsedWorkshopRow(
          packageId, partner, baseCost, shippingFee, labelFee, taxCost, totalAmount, invoiceNo, isRefund);
    }
  }

  /** Cộng 2 số, giữ null nếu cả hai đều null (để tổng giữ "—" khi mọi dòng đều rỗng). */
  private static BigDecimal addNullable(BigDecimal sum, BigDecimal value) {
    if (value == null) {
      return sum;
    }
    return sum == null ? value : sum.add(value);
  }
}
