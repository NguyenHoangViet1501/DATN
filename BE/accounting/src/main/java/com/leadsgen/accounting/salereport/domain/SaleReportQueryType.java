package com.leadsgen.accounting.salereport.domain;

/** Loại query Sale report: DATE_RANGE (khoảng ngày d_order) hoặc PACKAGE_IDS (danh sách Package ID từ file import). */
public enum SaleReportQueryType {
  DATE_RANGE,
  PACKAGE_IDS
}
