package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.reconciliation.RevenueReconciliationService;
import com.leadsgen.accounting.reconciliation.dto.ImportReconcileResponse;
import com.leadsgen.accounting.reconciliation.dto.ReconciliationResponse;
import com.leadsgen.accounting.salereport.domain.SaleReportImportJob;
import com.leadsgen.accounting.salereport.domain.SaleReportImportStatus;
import com.leadsgen.accounting.salereport.dto.SaleReportImportJobPageResponse;
import com.leadsgen.accounting.salereport.dto.SaleReportImportJobResponse;
import com.leadsgen.accounting.salereport.dto.SaleReportImportSummary;
import com.leadsgen.accounting.salereport.exception.SaleReportImportJobNotFoundException;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vòng đời job import Sale report. {@code submit} lưu job PENDING (commit ngay) rồi phát event để
 * worker @Async xử lý nền. Các mark* chạy transaction riêng để trạng thái luôn được ghi kể cả khi
 * transaction import chính rollback.
 */
@Service
@RequiredArgsConstructor
public class SaleReportImportJobServiceImpl implements SaleReportImportJobService {

  private static final int MAX_ERROR = 1000;
  private static final int MAX_TEXT = 4000;
  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);
  private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

  private final SaleReportImportJobRepository jobRepository;
  private final ApplicationEventPublisher eventPublisher;
  private final SaleReportImportService importService;
  private final RevenueReconciliationService reconciliationService;

  @Override
  public SaleReportImportJob submit(byte[] content, String sourceFile) {
    return submit(content, sourceFile, null);
  }

  @Override
  public SaleReportImportJob submit(byte[] content, String sourceFile, byte[] paymentContent) {
    SaleReportImportJob job =
        jobRepository.save(
            SaleReportImportJob.builder()
                .sourceFile(sourceFile)
                .status(SaleReportImportStatus.PENDING)
                .build());
    eventPublisher.publishEvent(
        new SaleReportImportSubmittedEvent(job.getId(), content, sourceFile, paymentContent));
    return job;
  }

  @Override
  public ImportReconcileResponse importAndReconcile(
      byte[] content, String sourceFile, int page, int size) {
    // Import ĐỒNG BỘ (không qua event/async) để đối soát ngay trong cùng request.
    SaleReportImportJob job =
        jobRepository.save(
            SaleReportImportJob.builder()
                .sourceFile(sourceFile)
                .status(SaleReportImportStatus.PENDING)
                .build());
    markRunning(job.getId());
    try {
      SaleReportImportSummary summary =
          importService.importSaleReport(content, sourceFile, job.getId());
      markSucceeded(job.getId(), summary);
      // Ghi snapshot (đóng băng) + trả kết quả LIVE (kèm line) trong cùng request.
      reconciliationService.reconcileAndPersist(job.getId());
      ReconciliationResponse recon = reconciliationService.reconcile(job.getId(), page, size);
      return new ImportReconcileResponse(
          job.getId().toString(),
          sourceFile,
          summary.rowsTotal(),
          summary.rowsImported(),
          summary.rowsSkipped(),
          recon);
    } catch (BusinessException e) {
      // Lỗi nghiệp vụ → message thân thiện cho job; rethrow để GlobalExceptionHandler trả
      // ApiResponse.
      markFailed(job.getId(), e.getMessage());
      throw e;
    } catch (RuntimeException e) {
      // Lỗi không lường trước: ghi message generic vào job (§1.17), rethrow cho handler xử lý HTTP.
      markFailed(job.getId(), ErrorCode.INTERNAL_ERROR.defaultMessage());
      throw e;
    }
  }

  @Override
  @Transactional(readOnly = true)
  public SaleReportImportJob get(UUID id) {
    return jobRepository
        .findById(id)
        .orElseThrow(() -> new SaleReportImportJobNotFoundException("Job không tồn tại: " + id));
  }

  @Override
  @Transactional(readOnly = true)
  public SaleReportImportJobResponse getJobResponse(UUID id) {
    SaleReportImportJob job = get(id);
    Map<UUID, Map<String, Long>> countsByJob = reconciliationService.countStatusByJob(List.of(id));
    return SaleReportImportJobResponse.from(
        job, countsByJob.getOrDefault(id, Map.of()));
  }

  @Override
  @Transactional(readOnly = true)
  public SaleReportImportJobPageResponse listJobs(
      int page, int size, LocalDate from, LocalDate to, boolean completed, String name) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    Instant fromInstant = (from == null ? MIN_DATE : from).atStartOfDay(VN_ZONE).toInstant();
    Instant toExclusive =
        (to == null ? MAX_DATE : to).plusDays(1).atStartOfDay(VN_ZONE).toInstant();
    Page<SaleReportImportJob> result =
        jobRepository.searchByName(
            completed, fromInstant, toExclusive, blankToNull(name), pageable);
    List<SaleReportImportJob> jobs = result.getContent();
    // Số đơn theo trạng thái đối soát cho các job của trang — 1 query batch (tránh N+1).
    Map<UUID, Map<String, Long>> countsByJob =
        reconciliationService.countStatusByJob(jobs.stream().map(SaleReportImportJob::getId).toList());
    List<SaleReportImportJobResponse> items =
        jobs.stream()
            .map(
                j ->
                    SaleReportImportJobResponse.from(
                        j, countsByJob.getOrDefault(j.getId(), Map.of())))
            .toList();
    return new SaleReportImportJobPageResponse(
        items,
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  @Transactional
  public void setCompleted(UUID id, boolean completed) {
    SaleReportImportJob job = get(id);
    job.setCompleted(completed);
    job.setCompletedAt(completed ? Instant.now() : null);
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void rename(UUID id, String name) {
    SaleReportImportJob job = get(id);
    job.setSourceFile(name);
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void softDelete(UUID id) {
    SaleReportImportJob job = get(id);
    if (job.isCompleted()) {
      throw new BusinessException(ErrorCode.SALE_REPORT_IMPORT_JOB_COMPLETED);
    }
    if (job.isDeleted()) {
      return;
    }
    job.setDeleted(true);
    job.setDeletedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markRunning(UUID id) {
    SaleReportImportJob job = get(id);
    job.setStatus(SaleReportImportStatus.RUNNING);
    job.setStartedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markSucceeded(UUID id, SaleReportImportSummary summary) {
    SaleReportImportJob job = get(id);
    job.setStatus(SaleReportImportStatus.SUCCEEDED);
    job.setRowsTotal(summary.rowsTotal());
    job.setRowsImported(summary.rowsImported());
    job.setRowsSkipped(summary.rowsSkipped());
    job.setSkippedReasons(cap(String.join("\n", summary.skipReasons()), MAX_TEXT));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markFailed(UUID id, String errorMessage) {
    SaleReportImportJob job = get(id);
    job.setStatus(SaleReportImportStatus.FAILED);
    job.setErrorMessage(cap(errorMessage, MAX_ERROR));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  private static String cap(String s, int max) {
    if (s == null) {
      return null;
    }
    return s.length() <= max ? s : s.substring(0, max);
  }

  /** Từ khoá rỗng/toàn khoảng trắng → null để query bỏ qua điều kiện tên. */
  private static String blankToNull(String s) {
    if (s == null) {
      return null;
    }
    String trimmed = s.trim();
    return trimmed.isEmpty() ? null : trimmed;
  }
}
