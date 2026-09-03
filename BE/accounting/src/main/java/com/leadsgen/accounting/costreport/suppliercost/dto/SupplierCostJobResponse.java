package com.leadsgen.accounting.costreport.suppliercost.dto;

import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostImportJob;
import java.time.Instant;

/** Trạng thái + kết quả 1 lần đối soát giá vốn tự tính (client poll GET). */
public record SupplierCostJobResponse(
    String jobId,
    String status,
    String sourceFile,
    String workshopFile,
    int rowsTotal,
    int rowsImported,
    int rowsSkipped,
    int linesMissingPrice,
    int packagesTotal,
    int packagesMatched,
    int packagesMismatch,
    int packagesMissingPrice,
    String errorMessage,
    boolean completed,
    Instant completedAt,
    Integer workshopMatched,
    Integer workshopUnmatched,
    String workshopConflicts,
    Instant workshopAppliedAt,
    Instant createdAt,
    Instant startedAt,
    Instant finishedAt) {

  public static SupplierCostJobResponse from(SupplierCostImportJob job) {
    return new SupplierCostJobResponse(
        job.getId() == null ? null : job.getId().toString(),
        job.getStatus() == null ? null : job.getStatus().name(),
        job.getSourceFile(),
        job.getWorkshopFile(),
        job.getRowsTotal(),
        job.getRowsImported(),
        job.getRowsSkipped(),
        job.getLinesMissingPrice(),
        job.getPackagesTotal(),
        job.getPackagesMatched(),
        job.getPackagesMismatch(),
        job.getPackagesMissingPrice(),
        job.getErrorMessage(),
        job.isCompleted(),
        job.getCompletedAt(),
        job.getWorkshopMatched(),
        job.getWorkshopUnmatched(),
        job.getWorkshopConflicts(),
        job.getWorkshopAppliedAt(),
        job.getCreatedAt(),
        job.getStartedAt(),
        job.getFinishedAt());
  }
}
