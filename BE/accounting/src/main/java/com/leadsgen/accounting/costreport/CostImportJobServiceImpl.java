package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostImportJob;
import com.leadsgen.accounting.costreport.domain.CostImportJobKind;
import com.leadsgen.accounting.costreport.domain.CostImportStatus;
import com.leadsgen.accounting.costreport.domain.ReconStatus;
import com.leadsgen.accounting.costreport.dto.CostImportJobPageResponse;
import com.leadsgen.accounting.costreport.dto.CostImportJobResponse;
import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.costreport.exception.CostImportJobNotFoundException;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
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
 * Vòng đời job import giá vốn. {@code submit} lưu job PENDING (commit ngay) rồi phát event để
 * worker \@Async xử lý nền. Các mark* chạy transaction riêng để trạng thái luôn được ghi kể cả khi
 * transaction import chính rollback.
 */
@Service
@RequiredArgsConstructor
public class CostImportJobServiceImpl implements CostImportJobService {

  private static final int MAX_ERROR = 1000;
  private static final int MAX_TEXT = 4000;
  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);
  private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

  private final CostImportJobRepository jobRepository;
  private final CostRecordRepository recordRepository;
  private final ApplicationEventPublisher eventPublisher;

  @Override
  public CostImportJob submit(byte[] content, String sourceFile) {
    return submit(content, sourceFile, null, null);
  }

  @Override
  public CostImportJob submit(
      byte[] content, String sourceFile, byte[] workshopContent, String workshopSourceFile) {
    return submitJob(
        content,
        sourceFile,
        workshopContent,
        workshopSourceFile,
        CostImportJobKind.COST_RECON,
        null);
  }

  @Override
  public CostImportJob submitMonthlyInvoice(byte[] content, String sourceFile, YearMonth month) {
    // Không nhận file xưởng ở luồng này: số xưởng lấy từ các lần đối soát giá vốn ĐÃ HOÀN THÀNH qua
    // nút "Fill hoá đơn" (xem CostInvoiceFillService).
    return submitJob(
        content, sourceFile, null, null, CostImportJobKind.MONTHLY_INVOICE, month.atDay(1));
  }

  /** Lưu job PENDING (commit ngay) rồi phát event cho worker @Async — dùng chung cho 2 loại kỳ. */
  private CostImportJob submitJob(
      byte[] content,
      String sourceFile,
      byte[] workshopContent,
      String workshopSourceFile,
      CostImportJobKind kind,
      LocalDate invoiceMonth) {
    CostImportJob job =
        jobRepository.save(
            CostImportJob.builder()
                .sourceFile(sourceFile)
                .status(CostImportStatus.PENDING)
                .kind(kind)
                .invoiceMonth(invoiceMonth)
                .build());
    eventPublisher.publishEvent(
        new CostReportImportSubmittedEvent(
            job.getId(),
            content,
            sourceFile,
            workshopContent,
            workshopSourceFile,
            invoiceMonth == null ? null : YearMonth.from(invoiceMonth)));
    return job;
  }

  @Override
  @Transactional(readOnly = true)
  public CostImportJob get(UUID id) {
    return jobRepository
        .findById(id)
        .orElseThrow(() -> new CostImportJobNotFoundException("Job không tồn tại: " + id));
  }

  @Override
  @Transactional(readOnly = true)
  public CostImportJobResponse getJobResponse(UUID id) {
    CostImportJob job = get(id);
    Map<UUID, Map<String, Long>> countsByJob = statusCountsByJob(List.of(job));
    return CostImportJobResponse.from(job, countsByJob.getOrDefault(id, Map.of()));
  }

  @Override
  @Transactional(readOnly = true)
  public CostImportJobPageResponse listJobs(
      int page,
      int size,
      LocalDate from,
      LocalDate to,
      Boolean completed,
      String name,
      CostImportJobKind kind) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    Instant fromInstant = (from == null ? MIN_DATE : from).atStartOfDay(VN_ZONE).toInstant();
    Instant toExclusive =
        (to == null ? MAX_DATE : to).plusDays(1).atStartOfDay(VN_ZONE).toInstant();
    Page<CostImportJob> result =
        jobRepository.searchByName(
            completed,
            fromInstant,
            toExclusive,
            blankToNull(name),
            kind == null ? CostImportJobKind.COST_RECON : kind,
            pageable);
    List<CostImportJob> jobs = result.getContent();
    Map<UUID, Map<String, Long>> countsByJob = statusCountsByJob(jobs);
    List<CostImportJobResponse> items =
        jobs.stream()
            .map(j -> CostImportJobResponse.from(j, countsByJob.getOrDefault(j.getId(), Map.of())))
            .toList();
    return new CostImportJobPageResponse(
        items,
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  @Transactional
  public void setCompleted(UUID id, boolean completed) {
    CostImportJob job = get(id);
    job.setCompleted(completed);
    job.setCompletedAt(completed ? Instant.now() : null);
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void softDelete(UUID id) {
    CostImportJob job = get(id);
    if (job.isCompleted()) {
      throw new BusinessException(ErrorCode.COST_IMPORT_JOB_COMPLETED);
    }
    if (job.isDeleted()) {
      return;
    }
    job.setDeleted(true);
    job.setDeletedAt(Instant.now());
    jobRepository.save(job);
  }

  /** Map job_id → (trạng thái → số package) cho tập job (1 query batch, tránh N+1). */
  private Map<UUID, Map<String, Long>> statusCountsByJob(List<CostImportJob> jobs) {
    List<UUID> ids = jobs.stream().map(CostImportJob::getId).toList();
    Map<UUID, Map<String, Long>> out = new HashMap<>();
    if (ids.isEmpty()) {
      return out;
    }
    for (Object[] row : recordRepository.countPackagesByStatus(ids)) {
      UUID jobId = (UUID) row[0];
      ReconStatus status = (ReconStatus) row[1];
      long count = ((Number) row[2]).longValue();
      out.computeIfAbsent(jobId, k -> new HashMap<>()).put(status.name(), count);
    }
    return out;
  }

  @Override
  @Transactional
  public void markRunning(UUID id) {
    CostImportJob job = get(id);
    job.setStatus(CostImportStatus.RUNNING);
    job.setStartedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void recordWorkshopResult(UUID id, WorkshopApplyResult result) {
    CostImportJob job = get(id);
    job.setWorkshopTotal(result.total());
    job.setWorkshopMatched(result.matched());
    job.setWorkshopUnmatched(result.unmatched());
    job.setWorkshopConflicts(
        result.conflicts().isEmpty() ? null : cap(String.join("\n", result.conflicts()), MAX_TEXT));
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markSucceeded(UUID id, CostImportSummary summary) {
    CostImportJob job = get(id);
    job.setStatus(CostImportStatus.SUCCEEDED);
    job.setRowsTotal(summary.rowsTotal());
    job.setRowsImported(summary.rowsImported());
    job.setRowsSkipped(summary.rowsSkipped());
    job.setRowsOutOfMonth(summary.rowsOutOfMonth());
    job.setSkippedReasons(cap(String.join("\n", summary.skipReasons()), MAX_TEXT));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markInvoiceFilled(UUID id) {
    CostImportJob job = get(id);
    job.setInvoiceFilledAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void addImportedRows(UUID id, CostImportSummary summary) {
    CostImportJob job = get(id);
    job.setRowsTotal(job.getRowsTotal() + summary.rowsTotal());
    job.setRowsImported(job.getRowsImported() + summary.rowsImported());
    job.setRowsSkipped(job.getRowsSkipped() + summary.rowsSkipped());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void rename(UUID id, String name) {
    CostImportJob job = get(id);
    job.setSourceFile(name);
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markFailed(UUID id, String errorMessage) {
    CostImportJob job = get(id);
    job.setStatus(CostImportStatus.FAILED);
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
