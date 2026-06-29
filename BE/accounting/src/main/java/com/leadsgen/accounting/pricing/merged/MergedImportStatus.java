package com.leadsgen.accounting.pricing.merged;

/** Trạng thái job import giá đầy đủ (async): chờ → đang chạy → xong/thất bại. */
public enum MergedImportStatus {
  PENDING,
  RUNNING,
  SUCCEEDED,
  FAILED
}
