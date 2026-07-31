package com.leadsgen.accounting.costreport.domain;

/** Loại file được import bổ sung vào 1 kỳ đối soát giá vốn. */
public enum CostSupplementKind {
  /** File Sale report — cập nhật số CMS, ghi lịch sử theo TỪNG LINE-ITEM (order + SKU). */
  REPORT,
  /** File xưởng (template) — cập nhật số xưởng, ghi lịch sử theo PACKAGE. */
  WORKSHOP
}
