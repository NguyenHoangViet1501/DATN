package com.leadsgen.accounting.costreport.domain;

/**
 * Hai ghi chú do HỆ THỐNG tự ghi khi áp file xưởng — tách riêng để cả nơi GHI (áp file xưởng) và
 * nơi GỠ (thu hồi lần bổ sung) dùng cùng một chuỗi, không chép tay ở 2 chỗ.
 *
 * <p>Chỉ ghi chú đúng bằng một trong hai chuỗi này mới bị coi là của hệ thống và bị xoá khi thu
 * hồi; ghi chú kế toán tự viết luôn được giữ.
 *
 * <p>Đây chỉ là NHÃN để kế toán đọc và lọc — KHÔNG phải nguồn sự thật. Mọi phép tính tiền (đối
 * soát, tab "Tổng hợp invoice") đọc cột {@code paid_and_refunded} / {@code refund_total_amount} của
 * {@link CostRecord}, vì ghi chú thì sửa được nên không được phép làm đổi số tiền.
 */
public final class CostAutoNote {

  /** Package chỉ có ở sheet Refund của file xưởng. */
  public static final String REFUND = "refund";

  /** Package có ở CẢ sheet invoice VÀ sheet refund — đã trả tiền rồi được hoàn lại. */
  public static final String PAID_AND_REFUNDED = "đã trả và refund";

  private CostAutoNote() {}

  /**
   * Nhãn hệ thống của một package, suy từ DỮ LIỆU của file xưởng — {@code null} = package phải trả
   * bình thường, không có nhãn nào.
   *
   * <p>Suy từ cột chứ không từ chữ trong ghi chú cũ: nhờ vậy nhãn của đơn file xưởng đã định nghĩa
   * luôn được giữ (kế toán xoá là nó quay lại), còn đơn thường bị gõ nhầm chữ "refund" thì xoá được
   * — trước đây gõ nhầm là dính vĩnh viễn.
   *
   * @param paidAndRefunded package có ở CẢ sheet invoice và sheet refund
   * @param hasRefundAmount package có dòng ở sheet refund (cột {@code refund_total_amount} có giá
   *     trị)
   */
  public static String labelFor(boolean paidAndRefunded, boolean hasRefundAmount) {
    if (paidAndRefunded) {
      return PAID_AND_REFUNDED;
    }
    return hasRefundAmount ? REFUND : null;
  }

  /** Ghi chú này do hệ thống tự ghi (nên thu hồi được) hay do kế toán tự viết? */
  public static boolean isAuto(String note) {
    if (note == null) {
      return false;
    }
    String trimmed = note.trim();
    return REFUND.equalsIgnoreCase(trimmed) || PAID_AND_REFUNDED.equalsIgnoreCase(trimmed);
  }
}
