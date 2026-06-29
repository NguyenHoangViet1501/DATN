package com.leadsgen.accounting.pricing.merged.dto;

import com.leadsgen.accounting.pricing.merged.MergedImportStatus;
import java.time.LocalDate;

/**
 * Trạng thái job import giá đầy đủ (async) để client poll. PENDING/RUNNING: các số đếm null.
 * SUCCEEDED: điền số đếm. FAILED: {@code errorMessage}. Wire key → snake_case.
 */
public record MergedImportJobResponse(
    String jobId,
    MergedImportStatus status,
    String sourceFile,
    LocalDate dateVersion,
    Integer rowsTotal,
    Integer variantsPriced,
    Integer variantsCreated,
    Integer variantsSkippedOlder,
    Integer rowsSkipped,
    String errorMessage) {

  public static MergedImportJobResponse pending(
      String jobId, String sourceFile, LocalDate dateVersion) {
    return new MergedImportJobResponse(
        jobId,
        MergedImportStatus.PENDING,
        sourceFile,
        dateVersion,
        null,
        null,
        null,
        null,
        null,
        null);
  }

  public MergedImportJobResponse withStatus(MergedImportStatus newStatus) {
    return new MergedImportJobResponse(
        jobId,
        newStatus,
        sourceFile,
        dateVersion,
        rowsTotal,
        variantsPriced,
        variantsCreated,
        variantsSkippedOlder,
        rowsSkipped,
        errorMessage);
  }

  public MergedImportJobResponse succeeded(MergedImportResultResponse r) {
    return new MergedImportJobResponse(
        jobId,
        MergedImportStatus.SUCCEEDED,
        sourceFile,
        dateVersion,
        r.rowsTotal(),
        r.variantsPriced(),
        r.variantsCreated(),
        r.variantsSkippedOlder(),
        r.rowsSkipped(),
        null);
  }

  public MergedImportJobResponse failed(String message) {
    return new MergedImportJobResponse(
        jobId,
        MergedImportStatus.FAILED,
        sourceFile,
        dateVersion,
        null,
        null,
        null,
        null,
        null,
        message);
  }
}
