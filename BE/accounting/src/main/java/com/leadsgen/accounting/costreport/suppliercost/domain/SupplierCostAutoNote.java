package com.leadsgen.accounting.costreport.suppliercost.domain;

/**
 * Nhãn ghi chú do HỆ THỐNG tự ghi khi áp file xưởng — dùng ĐÚNG chuỗi của luồng đối soát giá vốn cũ
 * để kế toán đọc/lọc quen tay.
 *
 * <p>Chỉ là NHÃN: mọi phép tính tiền đọc cột {@code paid_and_refunded} / {@code
 * refund_total_amount}, vì ghi chú sửa được nên không được phép làm đổi số.
 */
public final class SupplierCostAutoNote {

  /** Package chỉ có ở sheet Refund của file xưởng. */
  public static final String REFUND = "refund";

  /** Package có ở CẢ sheet invoice VÀ sheet refund — đã trả tiền rồi được hoàn lại. */
  public static final String PAID_AND_REFUNDED = "đã trả và refund";

  private SupplierCostAutoNote() {}

  /** Nhãn suy từ DỮ LIỆU file xưởng; null = package phải trả bình thường. */
  public static String labelFor(boolean paidAndRefunded, boolean hasRefundAmount) {
    if (paidAndRefunded) {
      return PAID_AND_REFUNDED;
    }
    return hasRefundAmount ? REFUND : null;
  }

  /** Ghi chú do hệ thống ghi (được phép ghi đè) hay do kế toán tự viết (giữ nguyên)? */
  public static boolean isAuto(String note) {
    if (note == null || note.isBlank()) {
      return true;
    }
    String trimmed = note.trim();
    return REFUND.equalsIgnoreCase(trimmed) || PAID_AND_REFUNDED.equalsIgnoreCase(trimmed);
  }
}
