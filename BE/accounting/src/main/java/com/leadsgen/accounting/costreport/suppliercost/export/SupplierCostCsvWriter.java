package com.leadsgen.accounting.costreport.suppliercost.export;

import com.leadsgen.accounting.costreport.CostCsvFileName;
import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import java.io.IOException;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

/**
 * Ghi CSV cho đối soát giá vốn TỰ TÍNH — thuần tính toán + định dạng, KHÔNG inject repository
 * (handbook §1.5.1): nhận sẵn danh sách dòng đã lọc/đã sort, trả về bytes.
 *
 * <p>CSV khớp ĐÚNG bảng trên FE: 1 dòng / LINE-ITEM, cùng thứ tự cột, và các cột theo PACKAGE chỉ
 * ghi ở DÒNG ĐẦU của package (dòng sau để trống — nhìn như gộp ô, giống giao diện). Dòng cùng
 * package nằm liền nhau vì caller sort theo package. UTF-8 + BOM cho Excel tiếng Việt.
 *
 * <p>Ô trống xuất ra RỖNG (không phải "—" như FE) để Excel còn nhận ra cột số.
 */
public final class SupplierCostCsvWriter {

  private static final String PREFIX = "doi-soat-gia-von-tu-tinh";
  private static final DateTimeFormatter CSV_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  private SupplierCostCsvWriter() {}

  /** Header {@code Content-Disposition} kèm tên lần đối soát ở cuối, như bản giá vốn cũ. */
  public static String contentDisposition(SupplierReconStatus status, String reconName) {
    return CostCsvFileName.contentDispositionOf(PREFIX, statusSuffix(status), reconName);
  }

  /** Hậu tố theo trạng thái đang lọc; null = xuất tất cả. */
  private static String statusSuffix(SupplierReconStatus status) {
    if (status == null) {
      return "-tat-ca";
    }
    return switch (status) {
      case MATCHED -> "-khop";
      case MISMATCH -> "-lech";
      case MISSING_PRICE -> "-thieu-gia";
      case NO_INFO -> "-chua-co-so-xuong";
    };
  }

  public static byte[] write(List<SupplierCostRecord> records) {
    StringWriter sw = new StringWriter();
    sw.write('﻿'); // BOM UTF-8
    CSVFormat fmt = CSVFormat.DEFAULT.builder().setRecordSeparator("\r\n").build();
    try (CSVPrinter csv = new CSVPrinter(sw, fmt)) {
      csv.printRecord(header());
      String prevKey = null;
      for (SupplierCostRecord r : records) {
        String key = packageKey(r);
        boolean head = !key.equals(prevKey);
        prevKey = key;
        csv.printRecord(row(r, head));
      }
    } catch (IOException e) {
      throw new CostReportImportException("Không tạo được file CSV đối soát giá vốn tự tính.", e);
    }
    return sw.toString().getBytes(StandardCharsets.UTF_8);
  }

  private static List<String> header() {
    return List.of(
        "Payment date",
        // Ngày duyệt đơn (D_ACCEPTED).
        "Accepted date",
        "S_ORDER_ID",
        "PACKAGE_ID",
        "BURGER_SKU",
        "SUP_SKU",
        // Trạng thái đơn của report (cột STATE) — khác cột "Trạng thái" ở cuối là trạng thái ĐỐI
        // SOÁT.
        "Status",
        "Quantity",
        "Side",
        "Front",
        "Back",
        "Other sides",
        "Country",
        "Shipping method",
        "Partner",
        // Nhóm cột hệ thống TỰ TÍNH từ bảng giá trả sup.
        "SUP_COST",
        "Tổng base/pkg",
        "Base xưởng",
        "Chênh lệch base",
        "SUP_SHIPPING_FEE",
        "Tổng ship/pkg",
        "Shipping fee xưởng",
        "Chênh lệch ship",
        "SUP_LABEL_COST",
        "Tổng label/pkg",
        "Label xưởng",
        "Chênh lệch label",
        "SUP_TAX_COST",
        "Tổng tax/pkg",
        "Tax xưởng",
        "Chênh lệch tax",
        "Tổng package",
        "Tổng theo xưởng",
        "Chênh lệch tổng",
        "Invoice no.",
        "Trạng thái",
        "Ghi chú");
  }

  private static List<String> row(SupplierCostRecord r, boolean head) {
    return List.of(
        date(r.getPaymentDate()),
        date(r.getAcceptedDate()),
        text(r.getOrderId()),
        text(r.getPackageId()),
        text(r.getSku()),
        text(r.getFfSku()),
        // Trạng thái của TỪNG LINE-ITEM (như trên FE) → ghi ở mọi dòng, không chỉ dòng đầu.
        text(r.getState()),
        String.valueOf(r.getQty()),
        String.valueOf(r.getSideFront() + r.getSideBack() + r.getSideOther()),
        String.valueOf(r.getSideFront()),
        String.valueOf(r.getSideBack()),
        String.valueOf(r.getSideOther()),
        text(r.getCountry()),
        text(r.getShippingMethod()),
        headOnly(head, text(r.getPartner())),
        money(r.getSelfBase()),
        headOnly(head, money(r.getPkgSelfBase())),
        headOnly(head, money(r.getBaseCost())),
        headOnly(head, money(r.getBaseDiff())),
        money(r.getSelfShip()),
        headOnly(head, money(r.getPkgSelfShip())),
        headOnly(head, money(r.getShippingFee())),
        headOnly(head, money(r.getShipDiff())),
        money(r.getSelfLabel()),
        headOnly(head, money(r.getPkgSelfLabel())),
        headOnly(head, money(r.getLabelFee())),
        headOnly(head, money(r.getLabelDiff())),
        money(r.getSelfTax()),
        headOnly(head, money(r.getPkgSelfTax())),
        headOnly(head, money(r.getTaxCost())),
        headOnly(head, money(r.getTaxDiff())),
        headOnly(head, money(r.getPkgSelfTotal())),
        headOnly(head, money(r.getTotalAmount())),
        headOnly(head, money(r.getTotalDiff())),
        headOnly(head, text(r.getInvoiceNo())),
        headOnly(head, statusLabel(r.getReconStatus())),
        headOnly(head, text(r.getNote())));
  }

  /** Khoá gộp ô theo package — trùng cách FE nhóm dòng ({@code order|package}). */
  private static String packageKey(SupplierCostRecord r) {
    return text(r.getOrderId()) + "|" + text(r.getPackageId());
  }

  /** Ô của cột theo PACKAGE: chỉ ghi ở dòng đầu package, dòng sau để trống — khớp FE gộp ô. */
  private static String headOnly(boolean head, String value) {
    return head ? value : "";
  }

  private static String text(String v) {
    return v == null ? "" : v;
  }

  /** LocalDateTime → "dd/MM/yyyy" như FE; null → rỗng. */
  private static String date(LocalDateTime v) {
    return v == null ? "" : v.format(CSV_DATE);
  }

  /** BigDecimal → chuỗi 2 số thập phân; null → rỗng (Excel hiện ô trống). */
  private static String money(BigDecimal v) {
    return v == null ? "" : v.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }

  /** Nhãn tiếng Việt cho trạng thái đối soát (khớp chip trên FE). */
  private static String statusLabel(SupplierReconStatus status) {
    if (status == null) {
      return "";
    }
    return switch (status) {
      case MATCHED -> "Khớp";
      case MISMATCH -> "Lệch";
      case MISSING_PRICE -> "Thiếu giá";
      case NO_INFO -> "Chưa có số xưởng";
    };
  }
}
