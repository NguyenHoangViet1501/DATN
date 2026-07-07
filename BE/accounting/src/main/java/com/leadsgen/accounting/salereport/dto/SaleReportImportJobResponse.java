package com.leadsgen.accounting.salereport.dto;

import com.leadsgen.accounting.salereport.domain.SaleReportImportJob;
import java.time.Instant;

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
    Instant finishedAt) {

  public static SaleReportImportJobResponse from(SaleReportImportJob job) {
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
        job.getFinishedAt());
  }
}
