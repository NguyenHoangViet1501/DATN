package com.leadsgen.accounting.tax.importtax.dto;

import com.leadsgen.accounting.tax.importtax.domain.ImportTaxJob;
import com.leadsgen.accounting.tax.importtax.domain.ImportTaxJobDetail;
import java.time.Instant;
import java.util.List;

/** Trang thai + ket qua 1 job import thue. JSON key -> snake_case. */
public record ImportTaxJobResponse(
    String jobId,
    String status,
    String sourceFile,
    String calcType,
    java.time.LocalDateTime applyFrom,
    java.time.LocalDateTime applyTo,
    Instant revokedAt,
    int rowsTotal,
    int variantsPriced,
    int variantsCreated,
    int productsNotFound,
    int rowsSkipped,
    String errorMessage,
    Instant createdAt,
    Instant startedAt,
    Instant finishedAt,
    List<ImportTaxJobDetailResponse> details) {

  /** Khong kem chi tiet (dung cho list). */
  public static ImportTaxJobResponse from(ImportTaxJob job) {
    return from(job, List.of());
  }

  public static ImportTaxJobResponse from(ImportTaxJob job, List<ImportTaxJobDetail> details) {
    return new ImportTaxJobResponse(
        job.getId() == null ? null : job.getId().toString(),
        job.getStatus() == null ? null : job.getStatus().name(),
        job.getSourceFile(),
        job.getCalcType(),
        job.getApplyFrom(),
        job.getApplyTo(),
        job.getRevokedAt(),
        job.getRowsTotal(),
        job.getVariantsPriced(),
        job.getVariantsCreated(),
        job.getProductsNotFound(),
        job.getRowsSkipped(),
        job.getErrorMessage(),
        job.getCreatedAt(),
        job.getStartedAt(),
        job.getFinishedAt(),
        details.stream().map(ImportTaxJobDetailResponse::from).toList());
  }
}
