package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.domain.SaleReportQueryType;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Sự kiện: đã tạo job Sale report (PENDING) → worker nền chạy query Oracle. */
public record SaleReportJobSubmittedEvent(
    UUID jobId,
    LocalDate from,
    LocalDate to,
    List<String> packageIds,
    SaleReportQueryType queryType) {

  public SaleReportJobSubmittedEvent(UUID jobId, LocalDate from, LocalDate to) {
    this(jobId, from, to, List.of(), SaleReportQueryType.DATE_RANGE);
  }

  public SaleReportJobSubmittedEvent(UUID jobId, List<String> packageIds) {
    this(jobId, null, null, packageIds, SaleReportQueryType.PACKAGE_IDS);
  }
}
