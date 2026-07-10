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
    // Kết quả áp file xưởng khi import kèm cùng lúc (null = không kèm file xưởng).
    Integer workshopTotal,
    Integer workshopMatched,
    Integer workshopUnmatched,
    String workshopConflicts,
    boolean completed,
    Instant completedAt,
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
        job.getWorkshopTotal(),
        job.getWorkshopMatched(),
        job.getWorkshopUnmatched(),
        job.getWorkshopConflicts(),
        job.isCompleted(),
        job.getCompletedAt(),
        job.getCreatedAt(),
        job.getStartedAt(),
        job.getFinishedAt());
  }
}
