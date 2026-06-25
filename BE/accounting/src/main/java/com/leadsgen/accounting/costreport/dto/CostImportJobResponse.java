package com.leadsgen.accounting.costreport.dto;

import com.leadsgen.accounting.costreport.domain.CostImportJob;
import java.time.Instant;

/** Trạng thái + kết quả 1 job import giá vốn (client poll GET). JSON key → snake_case. */
public record CostImportJobResponse(
    String jobId,
    String status,
    String sourceFile,
    int rowsTotal,
    int rowsImported,
    int rowsSkipped,
    String errorMessage,
    String skippedReasons,
    Instant createdAt,
    Instant startedAt,
    Instant finishedAt) {

  public static CostImportJobResponse from(CostImportJob job) {
    return new CostImportJobResponse(
        job.getId() == null ? null : job.getId().toString(),
        job.getStatus() == null ? null : job.getStatus().name(),
        job.getSourceFile(),
        job.getRowsTotal(),
        job.getRowsImported(),
        job.getRowsSkipped(),
        job.getErrorMessage(),
        job.getSkippedReasons(),
        job.getCreatedAt(),
        job.getStartedAt(),
        job.getFinishedAt());
  }
}
