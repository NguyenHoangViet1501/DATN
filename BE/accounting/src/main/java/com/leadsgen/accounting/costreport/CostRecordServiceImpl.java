package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.CostRecordRepository.PackageTotalProjection;
import com.leadsgen.accounting.costreport.domain.CostRecord;
import com.leadsgen.accounting.costreport.domain.CostRecordNote;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import com.leadsgen.accounting.costreport.dto.CostRecordPageResponse;
import com.leadsgen.accounting.costreport.dto.CostRecordResponse;
import com.leadsgen.accounting.costreport.dto.CostRecordTotals;
import com.leadsgen.accounting.costreport.exception.CostReportImportException;
import java.io.IOException;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Đọc dữ liệu giá vốn đã lưu (phân trang phẳng theo line-item). */
@Service
@RequiredArgsConstructor
public class CostRecordServiceImpl implements CostRecordService {

  private final CostRecordRepository recordRepository;
  private final CostRecordNoteRepository noteRepository;

  /** Khoá map note theo package: order_id + "|" + package_id. */
  private static String noteKey(String orderId, String packageId) {
    return orderId + "|" + (packageId == null ? "" : packageId);
  }

  @Override
  @Transactional(readOnly = true)
  public CostRecordPageResponse recordsForJob(
      UUID jobId,
      int page,
      int size,
      String orderId,
      String packageId,
      String status,
      String invoiceNo,
      LocalDate from,
      LocalDate to) {
    Pageable pageable = PageRequest.of(page, size);
    // payment_date là LocalDateTime → from = đầu ngày, to = đầu ngày kế tiếp (mốc loại trừ, bao trọn
    // ngày to).
    LocalDateTime fromDt = from == null ? null : from.atStartOfDay();
    LocalDateTime toDt = to == null ? null : to.plusDays(1).atStartOfDay();
    Page<CostRecord> result =
        recordRepository.findByImportJobId(
            jobId,
            blankToNull(orderId),
            blankToNull(packageId),
            parseStatus(status),
            blankToNull(invoiceNo),
            fromDt,
            toDt,
            pageable);
    Map<String, String> notes = notesByPackage(jobId);
    List<CostRecordResponse> items =
        result.getContent().stream()
            .map(r -> CostRecordResponse.from(r, notes.get(noteKey(r.getOrderId(), r.getPackageId()))))
            .toList();
    // Hàng TỔNG tính trên TOÀN BỘ dòng khớp bộ lọc (query riêng, cùng bộ lọc) — không suy từ items vì
    // items chỉ là 1 trang.
    CostRecordTotals totals =
        sumTotals(
            recordRepository.findPackageTotals(
                jobId,
                blankToNull(orderId),
                blankToNull(packageId),
                parseStatus(status),
                blankToNull(invoiceNo),
                fromDt,
                toDt));
    return new CostRecordPageResponse(
        items,
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages(),
        totals);
  }

  /**
   * Cộng dồn số liệu đã gom theo package thành hàng TỔNG. Mỗi phần tử đầu vào = 1 package nên cộng
   * thẳng, không lo nhân trùng theo số dòng.
   */
  private static CostRecordTotals sumTotals(List<PackageTotalProjection> packages) {
    return new CostRecordTotals(
        sum(packages, PackageTotalProjection::getSupCost),
        sum(packages, PackageTotalProjection::getPkgBaseCms),
        sum(packages, PackageTotalProjection::getBaseCost),
        sum(packages, PackageTotalProjection::getBaseDiff),
        sum(packages, PackageTotalProjection::getSupShippingFee),
        sum(packages, PackageTotalProjection::getPkgShipCms),
        sum(packages, PackageTotalProjection::getShippingFee),
        sum(packages, PackageTotalProjection::getShipDiff),
        sum(packages, PackageTotalProjection::getSupLabelCost),
        sum(packages, PackageTotalProjection::getPkgLabelCms),
        sum(packages, PackageTotalProjection::getLabelFee),
        sum(packages, PackageTotalProjection::getLabelDiff),
        sum(packages, PackageTotalProjection::getSupTaxCost),
        sum(packages, PackageTotalProjection::getPkgTaxCms),
        sum(packages, PackageTotalProjection::getTaxCost),
        sum(packages, PackageTotalProjection::getTaxDiff),
        sum(packages, PackageTotalProjection::getTotalCms),
        sum(packages, PackageTotalProjection::getTotalAmount),
        sum(packages, PackageTotalProjection::getTotalDiff));
  }

  /** Σ 1 cột của các package (bỏ null); rỗng → 0 để FE luôn có số hiển thị ở hàng tổng. */
  private static BigDecimal sum(
      List<PackageTotalProjection> packages, Function<PackageTotalProjection, BigDecimal> field) {
    return packages.stream()
        .map(field)
        .filter(Objects::nonNull)
        .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  @Override
  @Transactional(readOnly = true)
  public byte[] exportCsv(
      UUID jobId,
      String orderId,
      String packageId,
      String status,
      String invoiceNo,
      LocalDate from,
      LocalDate to) {
    LocalDateTime fromDt = from == null ? null : from.atStartOfDay();
    LocalDateTime toDt = to == null ? null : to.plusDays(1).atStartOfDay();
    List<CostRecord> records =
        recordRepository
            .findByImportJobId(
                jobId,
                blankToNull(orderId),
                blankToNull(packageId),
                parseStatus(status),
                blankToNull(invoiceNo),
                fromDt,
                toDt,
                Pageable.unpaged())
            .getContent();
    return writeCsv(records, notesByPackage(jobId));
  }

  @Override
  @Transactional(readOnly = true)
  public List<String> invoiceNos(UUID jobId) {
    return recordRepository.findDistinctInvoiceNos(jobId);
  }

  @Override
  @Transactional
  public void saveNote(UUID jobId, String orderId, String packageId, String note) {
    String pkg = packageId == null ? "" : packageId;
    String trimmed = note == null ? null : note.strip();
    CostRecordNote entity =
        noteRepository
            .findByJobIdAndOrderIdAndPackageId(jobId, orderId, pkg)
            .orElseGet(
                () -> CostRecordNote.builder().jobId(jobId).orderId(orderId).packageId(pkg).build());
    entity.setNote(trimmed);
    noteRepository.save(entity);
  }

  /** Map (order|package) → note của cả job (1 query) để ghép vào response/CSV, tránh N+1. */
  private Map<String, String> notesByPackage(UUID jobId) {
    return noteRepository.findByJobId(jobId).stream()
        .filter(n -> n.getNote() != null && !n.getNote().isBlank())
        .collect(
            Collectors.toMap(
                n -> noteKey(n.getOrderId(), n.getPackageId()),
                CostRecordNote::getNote,
                (a, b) -> a));
  }

  /** CSV 1 dòng/package (đối soát theo package): cột như bảng FE. UTF-8 + BOM cho Excel tiếng Việt. */
  private static byte[] writeCsv(List<CostRecord> records, Map<String, String> notes) {
    StringWriter sw = new StringWriter();
    sw.write('﻿'); // BOM UTF-8
    CSVFormat fmt = CSVFormat.DEFAULT.builder().setRecordSeparator("\r\n").build();
    try (CSVPrinter csv = new CSVPrinter(sw, fmt)) {
      csv.printRecord(
          "S_ORDER_ID",
          "PACKAGE_ID",
          "Country",
          "Shipping method",
          // Bên trả phí ship — giải thích vì sao package có/không đối soát phí ship.
          "Ship trả bởi",
          "Partner",
          "Invoice no.",
          "Tổng base CMS",
          "Base xưởng",
          "Chênh lệch base",
          "Tổng ship CMS",
          "Shipping xưởng",
          "Chênh lệch ship",
          "Tổng label CMS",
          "Label xưởng",
          "Chênh lệch label",
          "Tổng tax CMS",
          "Tax xưởng",
          "Chênh lệch tax",
          "Tổng CMS",
          "Tổng xưởng",
          "Chênh lệch tổng",
          "Trạng thái",
          "Ghi chú");
      String prevKey = null;
      for (CostRecord r : records) {
        String key = r.getOrderId() + "|" + r.getPackageId();
        if (key.equals(prevKey)) {
          continue; // 1 dòng / package (số liệu đối soát ở cấp package)
        }
        prevKey = key;
        csv.printRecord(
            r.getOrderId(),
            r.getPackageId(),
            r.getCountry(),
            r.getShippingMethod(),
            r.getShippingPaidBy(),
            r.getPartner(),
            r.getInvoiceNo(),
            money(r.getPkgBaseCms()),
            money(r.getBaseCost()),
            money(r.getBaseDiff()),
            money(r.getPkgShipCms()),
            money(r.getShippingFee()),
            money(r.getShipDiff()),
            money(r.getPkgLabelCms()),
            money(r.getLabelFee()),
            money(r.getLabelDiff()),
            money(r.getPkgTaxCms()),
            money(r.getTaxCost()),
            money(r.getTaxDiff()),
            money(r.getTotalCms()),
            money(r.getTotalAmount()),
            money(r.getTotalDiff()),
            statusLabel(r.getReconStatus()),
            notes.getOrDefault(noteKey(r.getOrderId(), r.getPackageId()), ""));
      }
    } catch (IOException e) {
      throw new CostReportImportException("Không tạo được file CSV đối soát giá vốn.", e);
    }
    return sw.toString().getBytes(StandardCharsets.UTF_8);
  }

  /** BigDecimal → chuỗi 2 số thập phân; null → rỗng (Excel hiện ô trống). */
  private static String money(BigDecimal v) {
    return v == null ? "" : v.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }

  /** Nhãn tiếng Việt cho trạng thái (khớp FE). */
  private static String statusLabel(ReconStatus status) {
    if (status == null) {
      return "";
    }
    return switch (status) {
      case MATCHED -> "Khớp";
      case MISMATCH -> "Lệch";
      case NO_INFO -> "Không có thông tin";
    };
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  /** Chuỗi trạng thái (MATCHED/MISMATCH/NO_INFO) → enum; rỗng/không hợp lệ → null (bỏ lọc). */
  private static ReconStatus parseStatus(String status) {
    if (status == null || status.isBlank()) {
      return null;
    }
    try {
      return ReconStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      return null;
    }
  }
}
