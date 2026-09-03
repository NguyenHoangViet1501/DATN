package com.leadsgen.accounting.pricing.supplier.dto;

import com.leadsgen.accounting.pricing.domain.PriceImportJobDetail;
import com.leadsgen.accounting.pricing.dto.JobDetailResponse;
import com.leadsgen.accounting.pricing.supplier.domain.SupplierPriceImportJob;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/** Trạng thái + kết quả 1 job import bảng giá trả sup (client poll GET). */
public record SupplierImportJobResponse(
    String jobId,
    String status,
    String sourceFile,
    LocalDateTime applyFrom,
    LocalDateTime applyTo,
    Instant revokedAt,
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
  public static SupplierImportJobResponse from(SupplierPriceImportJob job) {
    return from(job, List.of());
  }

  public static SupplierImportJobResponse from(
      SupplierPriceImportJob job, List<PriceImportJobDetail> details) {
    return new SupplierImportJobResponse(
        job.getId() == null ? null : job.getId().toString(),
        job.getStatus() == null ? null : job.getStatus().name(),
        job.getSourceFile(),
        job.getApplyFrom(),
        job.getApplyTo(),
        job.getRevokedAt(),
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
