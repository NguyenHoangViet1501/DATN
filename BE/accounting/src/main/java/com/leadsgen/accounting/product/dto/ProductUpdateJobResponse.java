package com.leadsgen.accounting.product.dto;

import com.leadsgen.accounting.product.domain.ProductUpdateJob;
import java.time.Instant;

/** Trạng thái + kết quả 1 job "Update sản phẩm" (client poll GET). JSON key → snake_case. */
public record ProductUpdateJobResponse(
    String jobId,
    String status,
    String sourceFile,
    int rowsTotal,
    int variantsCreated,
    int variantsUpdated,
    int variantsUnchanged,
    int productsCreated,
    int categoriesCreated,
    int locationsCreated,
    int locationsUpdated,
    int rowsSkipped,
    String errorMessage,
    String skippedReasons,
    Instant createdAt,
    Instant startedAt,
    Instant finishedAt) {

  public static ProductUpdateJobResponse from(ProductUpdateJob job) {
    return new ProductUpdateJobResponse(
        job.getId() == null ? null : job.getId().toString(),
        job.getStatus() == null ? null : job.getStatus().name(),
        job.getSourceFile(),
        job.getRowsTotal(),
        job.getVariantsCreated(),
        job.getVariantsUpdated(),
        job.getVariantsUnchanged(),
        job.getProductsCreated(),
        job.getCategoriesCreated(),
        job.getLocationsCreated(),
        job.getLocationsUpdated(),
        job.getRowsSkipped(),
        job.getErrorMessage(),
        job.getSkippedReasons(),
        job.getCreatedAt(),
        job.getStartedAt(),
        job.getFinishedAt());
  }
}
