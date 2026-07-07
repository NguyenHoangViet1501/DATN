package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.domain.RefundRecord;
import com.leadsgen.accounting.salereport.SaleReportRecordRepository;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Parse file refund (Order ID, Refund Type, Quantity, Amount, Date, Partner...) rồi lưu theo job.
 * CHỈ giữ dòng Refund Type = refund và có Partner (để gom nhóm). quantity/amount trống → 0.
 * Re-import = xoá refund cũ của job rồi ghi lại. Bỏ qua dòng lỗi (không chặn cả file).
 */
@Service
@RequiredArgsConstructor
public class RefundImportServiceImpl implements RefundImportService {

  private static final Logger log = LoggerFactory.getLogger(RefundImportServiceImpl.class);
  private static final DateTimeFormatter DATE_FMT =
      DateTimeFormatter.ofPattern("M/d/yyyy", Locale.US);

  private final RefundRecordRepository refundRepository;
  private final SaleReportRecordRepository recordRepository;

  @Override
  @Transactional
  public int importRefunds(UUID jobId, byte[] content) {
    List<RefundRecord> rows = parse(jobId, content);
    // Chặn nhầm file (vd refund của kỳ/ngày khác): phải có ÍT NHẤT 1 đơn refund thuộc đúng job này
    // (order_id của refund khớp order_id có trong job). Không đơn nào khớp → báo lỗi thay vì "thành
    // công". Throw TRƯỚC khi xoá để GIỮ refund cũ khi upload nhầm file.
    Set<String> jobOrderIds = new HashSet<>(recordRepository.findOrderIdsByImportJobId(jobId));
    boolean anyRefunded =
        rows.stream().anyMatch(r -> r.getOrderId() != null && jobOrderIds.contains(r.getOrderId()));
    if (!jobOrderIds.isEmpty() && !anyRefunded) {
      throw new BusinessException(
          ErrorCode.REFUND_IMPORT_FAILED,
          "File refund không có đơn nào thuộc kỳ đối soát này (có thể là file của kỳ/ngày khác).");
    }
    refundRepository.deleteByJobId(jobId);
    refundRepository.saveAll(rows);
    log.info("Import refund job {}: lưu {} dòng refund.", jobId, rows.size());
    return rows.size();
  }

  private List<RefundRecord> parse(UUID jobId, byte[] content) {
    String text = new String(content, StandardCharsets.UTF_8);
    if (!text.isEmpty() && text.charAt(0) == '﻿') {
      text = text.substring(1); // bỏ BOM UTF-8
    }
    CSVFormat fmt =
        CSVFormat.DEFAULT
            .builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setAllowMissingColumnNames(true)
            .setAllowDuplicateHeaderNames(true)
            .setTrim(true)
            .setIgnoreEmptyLines(true)
            .build();
    List<RefundRecord> rows = new ArrayList<>();
    try (CSVParser parser = CSVParser.parse(new StringReader(text), fmt)) {
      for (CSVRecord r : parser) {
        // Nhận dòng khi có ĐỦ Amount + Partner + Date (KHÔNG cần Refund Type = refund nữa — nhiều
        // dòng refund để trống Refund Type nhưng vẫn có order id/amount/date/xưởng). Quantity thiếu
        // → 0.
        String partner = col(r, "Partner");
        String amountRaw = col(r, "Amount");
        LocalDate date = parseDate(col(r, "Date"));
        if (partner.isBlank() || amountRaw.isBlank() || date == null) {
          continue;
        }
        rows.add(
            RefundRecord.builder()
                .jobId(jobId)
                .orderId(emptyToNull(col(r, "Order ID")))
                .partnerName(partner)
                .quantity(parseDecimal(col(r, "Quantity")))
                .amount(parseDecimal(amountRaw))
                .refundDate(date)
                .build());
      }
    } catch (IOException e) {
      throw new BusinessException(ErrorCode.REFUND_IMPORT_FAILED, "Không đọc được file refund.", e);
    }
    if (rows.isEmpty()) {
      throw new BusinessException(
          ErrorCode.REFUND_IMPORT_FAILED,
          "File không có dòng refund hợp lệ (cần có Amount, Partner và Date).");
    }
    return rows;
  }

  /** Lấy cột theo tên (an toàn khi thiếu/không set); trim + trả "" nếu không có. */
  private static String col(CSVRecord r, String name) {
    if (!r.isMapped(name) || !r.isSet(name)) {
      return "";
    }
    String v = r.get(name);
    return v == null ? "" : v.trim();
  }

  private static String emptyToNull(String s) {
    return s == null || s.isBlank() ? null : s;
  }

  /** Số tiền/số lượng: bỏ dấu phẩy ngăn cách nghìn + "$"; trống/không hợp lệ → 0. */
  private static BigDecimal parseDecimal(String s) {
    if (s == null || s.isBlank()) {
      return BigDecimal.ZERO;
    }
    try {
      return new BigDecimal(s.replace(",", "").replace("$", "").trim());
    } catch (NumberFormatException e) {
      return BigDecimal.ZERO;
    }
  }

  /** Cột Date dạng "M/d/yyyy H:mm" → LocalDate (lấy phần ngày); không parse được → null. */
  private static LocalDate parseDate(String s) {
    if (s == null || s.isBlank()) {
      return null;
    }
    String datePart = s.trim().split("\\s+")[0];
    try {
      return LocalDate.parse(datePart, DATE_FMT);
    } catch (java.time.format.DateTimeParseException e) {
      return null;
    }
  }
}
