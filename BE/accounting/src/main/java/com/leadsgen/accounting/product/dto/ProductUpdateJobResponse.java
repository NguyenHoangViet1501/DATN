package com.leadsgen.accounting.product.dto;

import com.leadsgen.accounting.product.domain.ProductUpdateJob;
import com.leadsgen.accounting.product.domain.ProductUpdateJobDetail;
import java.time.Instant;
import java.util.List;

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
    Instant finishedAt,
    List<ProductUpdateJobDetailResponse> details) {

  /** Không kèm chi tiết (dùng cho response POST lúc PENDING + item trong list). */
  public static ProductUpdateJobResponse from(ProductUpdateJob job) {
    return from(job, List.of());
  }

  public static ProductUpdateJobResponse from(
      ProductUpdateJob job, List<ProductUpdateJobDetail> details) {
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
        job.getFinishedAt(),
        details.stream().map(ProductUpdateJobDetailResponse::from).toList());
  }
}
