package com.leadsgen.accounting.salereport.dto;

import com.leadsgen.accounting.salereport.domain.SaleReportImportJob;
import java.time.Instant;
import java.util.Map;

/** Trạng thái + kết quả 1 job import Sale report (client poll GET). JSON key → snake_case. */
public record SaleReportImportJobResponse(
    String jobId,
    String status,
    String sourceFile,
    int rowsTotal,
    int rowsImported,
    int rowsSkipped,
    String errorMessage,
    String skippedReasons,
    boolean completed,
    Instant completedAt,
    Instant createdAt,
    Instant startedAt,
    Instant finishedAt,
    // Số ĐƠN theo trạng thái đối soát (MATCHED/MISMATCH/MISSING_PRICE/NO_PAYMENT). Rỗng nếu chưa đối soát.
    Map<String, Long> statusCounts) {

  public static SaleReportImportJobResponse from(SaleReportImportJob job) {
    return from(job, Map.of());
  }

  public static SaleReportImportJobResponse from(
      SaleReportImportJob job, Map<String, Long> statusCounts) {
    return new SaleReportImportJobResponse(
        job.getId() == null ? null : job.getId().toString(),
        job.getStatus() == null ? null : job.getStatus().name(),
        job.getSourceFile(),
        job.getRowsTotal(),
        job.getRowsImported(),
        job.getRowsSkipped(),
        job.getErrorMessage(),
        job.getSkippedReasons(),
        job.isCompleted(),
        job.getCompletedAt(),
        job.getCreatedAt(),
        job.getStartedAt(),
        job.getFinishedAt(),
        statusCounts);
  }
}
