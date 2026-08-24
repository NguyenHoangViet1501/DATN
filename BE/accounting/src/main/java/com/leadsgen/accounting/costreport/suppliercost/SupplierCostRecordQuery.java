package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Bộ lọc bảng chi tiết đối soát giá vốn tự tính (gom thành object để không vượt ngưỡng tham số
 * §1.9). Chuỗi rỗng coi như KHÔNG lọc.
 *
 * @param from lọc theo payment_date từ ngày (bao gồm)
 * @param to lọc theo payment_date đến ngày (bao gồm cả ngày đó — quy về &lt; ngày kế)
 */
public record SupplierCostRecordQuery(
    UUID jobId,
    int page,
    int size,
    String orderId,
    String packageId,
    SupplierReconStatus status,
    String invoiceNo,
    LocalDate from,
    LocalDate to) {

  public String orderIdOrNull() {
    return blankToNull(orderId);
  }

  public String packageIdOrNull() {
    return blankToNull(packageId);
  }

  public String invoiceNoOrNull() {
    return blankToNull(invoiceNo);
  }

  public LocalDateTime fromAt() {
    return from == null ? null : from.atStartOfDay();
  }

  /** Đến ngày = hết ngày đó → so sánh với ĐẦU ngày kế tiếp (query dùng dấu &lt;). */
  public LocalDateTime toExclusive() {
    return to == null ? null : to.plusDays(1).atStartOfDay();
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }
}
