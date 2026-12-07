package com.leadsgen.accounting.reconciliation.history.domain;

/** Loại thao tác làm thay đổi kết quả của 1 kỳ đối soát doanh thu đã đối soát xong. */
public enum RevenueHistoryKind {
  /** Bổ sung payment_history (số tiền thực nhận). */
  PAYMENT_HISTORY,
  /** Nhập file sửa đối soát (tier, discount, base, ship, tax, scan, ghi chú). */
  LINE_CORRECTION,
  /** Nhập file remake — loại package làm lại khỏi đối soát. */
  REMAKE,
  /** Đối soát lại phần chưa khớp theo bảng giá hiện tại. */
  REPRICE
}
