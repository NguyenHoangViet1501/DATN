package com.leadsgen.accounting.salereport.domain;

/** Trạng thái job lấy Sale report từ Oracle (async). */
public enum SaleReportJobStatus {
  PENDING,
  RUNNING,
  SUCCEEDED,
  FAILED,
  CANCELLED
}
