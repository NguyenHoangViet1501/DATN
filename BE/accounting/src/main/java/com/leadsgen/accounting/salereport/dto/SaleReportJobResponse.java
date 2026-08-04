package com.leadsgen.accounting.salereport.dto;

import com.leadsgen.accounting.salereport.domain.SaleReportJob;
import com.leadsgen.accounting.salereport.domain.SaleReportJobStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Trạng thái job Sale report cho client poll (không kèm dữ liệu — lấy riêng ở /result). */
public record SaleReportJobResponse(
    UUID jobId,
    LocalDate fromDate,
    LocalDate toDate,
    String queryType,
    int packageCount,
    SaleReportJobStatus status,
    int rowCount,
    int colCount,
    boolean truncated,
    String errorMessage,
    Instant createdAt,
    Instant finishedAt) {

  public static SaleReportJobResponse from(SaleReportJob j) {
    return new SaleReportJobResponse(
        j.getId(),
        j.getFromDate(),
        j.getToDate(),
        j.getQueryType() != null ? j.getQueryType().name() : "DATE_RANGE",
        j.getPackageCount(),
        j.getStatus(),
        j.getRowCount(),
        j.getColCount(),
        j.isTruncated(),
        j.getErrorMessage(),
        j.getCreatedAt(),
        j.getFinishedAt());
  }
}
