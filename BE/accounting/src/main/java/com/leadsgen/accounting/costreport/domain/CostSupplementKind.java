package com.leadsgen.accounting.costreport.domain;

/** Loại file được import bổ sung vào 1 kỳ đối soát giá vốn. */
public enum CostSupplementKind {
  /** File Sale report — cập nhật số CMS, ghi lịch sử theo TỪNG LINE-ITEM (order + SKU). */
  REPORT,
  /** File xưởng (template) — cập nhật số xưởng, ghi lịch sử theo PACKAGE. */
  WORKSHOP,
  /**
   * Đối soát lại theo một ĐỢT bảng giá do kế toán chọn — ghi lịch sử theo TỪNG LINE-ITEM, cặp số
   * cũ/mới là số TỰ TÍNH (self_*) chứ không phải số xưởng.
   *
   * <p>KHÔNG thu hồi được: dựng lại số cũ cần cả các phần phí không lưu trong lịch sử (in, ưu tiên,
   * proactive). Muốn về bảng giá trước thì chọn lại đúng đợt đó — thao tác này lặp lại được.
   */
  PRICE_WINDOW
}
