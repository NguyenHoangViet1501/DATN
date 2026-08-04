package com.leadsgen.accounting.pricing.dto;

import com.leadsgen.accounting.pricing.domain.PriceImportJob;
import com.leadsgen.accounting.pricing.domain.PriceImportJobDetail;
import java.time.Instant;
import java.util.List;

/** Trạng thái + kết quả 1 job import (client poll GET). JSON key → snake_case. */
public record PriceImportJobResponse(
    String jobId,
    String status,
    String sourceFile,
    String priceSource,
    Instant revokedAt,
    java.time.LocalDateTime applyFrom,
    java.time.LocalDateTime applyTo,
    String locationId,
    int rowsTotal,
    int variantsPriced,
    int variantsCreated,
    int productsCreated,
    int rowsSkipped,
    String errorMessage,
    Instant createdAt,
    Instant startedAt,
    Instant finishedAt,
    List<JobDetailResponse> details) {

  /** Không kèm chi tiết (dùng cho response POST lúc PENDING). */
  public static PriceImportJobResponse from(PriceImportJob job) {
    return from(job, List.of());
  }

  public static PriceImportJobResponse from(
      PriceImportJob job, List<PriceImportJobDetail> details) {
    return new PriceImportJobResponse(
        job.getId() == null ? null : job.getId().toString(),
        job.getStatus() == null ? null : job.getStatus().name(),
        job.getSourceFile(),
        job.getPriceSource() == null ? null : job.getPriceSource().name(),
        job.getRevokedAt(),
        job.getApplyFrom(),
        job.getApplyTo(),
        job.getLocationId(),
        job.getRowsTotal(),
        job.getVariantsPriced(),
        job.getVariantsCreated(),
        job.getProductsCreated(),
        job.getRowsSkipped(),
        job.getErrorMessage(),
        job.getCreatedAt(),
        job.getStartedAt(),
        job.getFinishedAt(),
        details.stream().map(JobDetailResponse::from).toList());
  }
}
