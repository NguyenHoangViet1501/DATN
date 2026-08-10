package com.leadsgen.accounting.costreport.dto;

import com.leadsgen.accounting.costreport.domain.CostImportJob;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

/** Trạng thái + kết quả 1 job import giá vốn (client poll GET). JSON key → snake_case. */
public record CostImportJobResponse(
    String jobId,
    String status,
    String sourceFile,
    int rowsTotal,
    int rowsImported,
    int rowsSkipped,
    // COST_RECON | MONTHLY_INVOICE — FE dựa vào đây để hiện nút "Fill hoá đơn" và ẩn 2 nút bổ sung.
    String kind,
    // Tháng của kỳ invoice theo tháng (null với kỳ đối soát giá vốn) + số dòng bị loại vì ngoài
    // tháng.
    LocalDate invoiceMonth,
    int rowsOutOfMonth,
    Instant invoiceFilledAt,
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
    Instant finishedAt,
    // Số PACKAGE theo trạng thái đối soát (MATCHED/MISMATCH/NO_INFO). Rỗng nếu chưa áp file xưởng.
    Map<String, Long> statusCounts) {

  public static CostImportJobResponse from(CostImportJob job) {
    return from(job, Map.of());
  }

  public static CostImportJobResponse from(CostImportJob job, Map<String, Long> statusCounts) {
    return new CostImportJobResponse(
        job.getId() == null ? null : job.getId().toString(),
        job.getStatus() == null ? null : job.getStatus().name(),
        job.getSourceFile(),
        job.getRowsTotal(),
        job.getRowsImported(),
        job.getRowsSkipped(),
        job.getKind() == null ? null : job.getKind().name(),
        job.getInvoiceMonth(),
        job.getRowsOutOfMonth(),
        job.getInvoiceFilledAt(),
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
        job.getFinishedAt(),
        statusCounts);
  }
}
