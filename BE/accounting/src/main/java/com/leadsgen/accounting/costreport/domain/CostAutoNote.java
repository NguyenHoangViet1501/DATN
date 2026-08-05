package com.leadsgen.accounting.costreport.domain;

/**
 * Hai ghi chú do HỆ THỐNG tự ghi khi áp file xưởng — tách riêng để cả nơi GHI (áp file xưởng) và
 * nơi GỠ (thu hồi lần bổ sung) dùng cùng một chuỗi, không chép tay ở 2 chỗ.
 *
 * <p>Chỉ ghi chú đúng bằng một trong hai chuỗi này mới bị coi là của hệ thống và bị xoá khi thu
 * hồi; ghi chú kế toán tự viết luôn được giữ.
 */
public final class CostAutoNote {

  /** Package chỉ có ở sheet Refund của file xưởng. */
  public static final String REFUND = "refund";

  /** Package có ở CẢ sheet invoice VÀ sheet refund — đã trả tiền rồi được hoàn lại. */
  public static final String PAID_AND_REFUNDED = "đã trả và refund";

  private CostAutoNote() {}

  /** Ghi chú này do hệ thống tự ghi (nên thu hồi được) hay do kế toán tự viết? */
  public static boolean isAuto(String note) {
    if (note == null) {
      return false;
    }
    String trimmed = note.trim();
    return REFUND.equalsIgnoreCase(trimmed) || PAID_AND_REFUNDED.equalsIgnoreCase(trimmed);
  }
}
