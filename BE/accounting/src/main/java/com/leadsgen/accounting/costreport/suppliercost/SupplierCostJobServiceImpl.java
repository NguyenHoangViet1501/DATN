package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.domain.CostImportStatus;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.costreport.exception.CostImportJobNotFoundException;
import com.leadsgen.accounting.costreport.suppliercost.SupplierCostPackageRecalculator.Summary;
import com.leadsgen.accounting.costreport.suppliercost.SupplierCostRecordRepository.PackageTotals;
import com.leadsgen.accounting.costreport.suppliercost.SupplierCostRecordRepository.RefundFlags;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostAutoNote;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostImportJob;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostRecord;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierReconStatus;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostRecordPageResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostRecordResponse;
import com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostTotals;
import com.leadsgen.accounting.costreport.suppliercost.export.SupplierCostCsvWriter;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vòng đời lần đối soát giá vốn tự tính. {@code submit} lưu job PENDING (commit ngay) rồi phát
 * event cho worker @Async; các mark* chạy transaction riêng để trạng thái luôn được ghi kể cả khi
 * transaction tính toán rollback.
 */
@Service
@RequiredArgsConstructor
public class SupplierCostJobServiceImpl implements SupplierCostJobService {

  private static final int MAX_ERROR = 1000;
  private static final int MAX_TEXT = 4000;
  private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate MIN_DATE = LocalDate.of(1970, 1, 1);
  private static final LocalDate MAX_DATE = LocalDate.of(9999, 12, 31);

  private final SupplierCostImportJobRepository jobRepository;
  private final SupplierCostRecordRepository recordRepository;
  private final SupplierCostReconService reconService;
  private final ApplicationEventPublisher eventPublisher;

  @Override
  public SupplierCostImportJob submit(
      byte[] content, String sourceFile, byte[] workshopContent, String workshopFile) {
    SupplierCostImportJob job =
        jobRepository.save(
            SupplierCostImportJob.builder()
                .sourceFile(sourceFile)
                .status(CostImportStatus.PENDING)
                .build());
    eventPublisher.publishEvent(
        new SupplierCostReconSubmittedEvent(
            job.getId(), content, sourceFile, workshopContent, workshopFile));
    return job;
  }

  @Override
  @Transactional(readOnly = true)
  public SupplierCostImportJob get(UUID id) {
    return jobRepository
        .findById(id)
        .orElseThrow(() -> new CostImportJobNotFoundException("Lần đối soát không tồn tại: " + id));
  }

  @Override
  @Transactional(readOnly = true)
  public Page<SupplierCostImportJob> list(
      int page, int size, LocalDate from, LocalDate to, Boolean completed, String q) {
    Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    Instant fromInstant = (from == null ? MIN_DATE : from).atStartOfDay(VN_ZONE).toInstant();
    Instant toExclusive =
        (to == null ? MAX_DATE : to).plusDays(1).atStartOfDay(VN_ZONE).toInstant();
    String fileQuery = (q == null || q.isBlank()) ? null : q.trim();
    return jobRepository.search(fromInstant, toExclusive, completed, fileQuery, pageable);
  }

  @Override
  @Transactional
  public void setCompleted(UUID id, boolean completed) {
    SupplierCostImportJob job = get(id);
    job.setCompleted(completed);
    job.setCompletedAt(completed ? Instant.now() : null);
    jobRepository.save(job);
  }

  @Override
  @Transactional(readOnly = true)
  public SupplierCostRecordPageResponse records(SupplierCostRecordQuery query) {
    Pageable pageable =
        PageRequest.of(
            query.page(), query.size(), Sort.by("packageId").ascending().and(Sort.by("id")));
    Page<SupplierCostRecordResponse> result =
        recordRepository
            .search(
                query.jobId(),
                query.orderIdOrNull(),
                query.packageIdOrNull(),
                query.status(),
                query.invoiceNoOrNull(),
                query.fromAt(),
                query.toExclusive(),
                query.totalDiffFilterOff(),
                query.totalDiffsForIn(),
                query.noteFilterOff(),
                query.notesForIn(),
                query.paymentDateFilterOff(),
                query.paymentDatesForIn(),
                query.partnerFilterOff(),
                query.partnersForIn(),
                pageable)
            .map(SupplierCostRecordResponse::from);
    return new SupplierCostRecordPageResponse(
        result.getContent(),
        totalsOf(query),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages(),
        distinctTotalDiffs(query),
        distinctNotes(query),
        distinctPaymentDates(query),
        distinctPartners(query));
  }

  /**
   * Bốn danh sách nguồn cho dropdown lọc của cột (Chênh lệch tổng · Ghi chú · Payment date ·
   * Partner). Mỗi danh sách áp mọi bộ lọc đang bật NGOẠI TRỪ bộ lọc của CHÍNH cột đó — lọc chéo
   * kiểu Excel: chọn 1 xưởng thì dropdown chênh lệch chỉ còn giá trị của xưởng đó (trước đây vẫn
   * liệt kê giá trị của xưởng đã bị lọc mất, tick vào là bảng trống), còn dropdown của chính cột
   * đang lọc vẫn hiện đủ để bỏ tick.
   *
   * <p>Cột bị TẮT thì danh sách {@code …ForIn} truyền vào chỉ là chỗ giữ chỗ (mệnh đề đã bị cờ
   * {@code off} vô hiệu) nhưng vẫn phải KHÁC RỖNG vì {@code in ()} là SQL không hợp lệ.
   */
  private List<BigDecimal> distinctTotalDiffs(SupplierCostRecordQuery query) {
    return recordRepository.findDistinctTotalDiffs(
        query.jobId(),
        query.orderIdOrNull(),
        query.packageIdOrNull(),
        query.status(),
        query.invoiceNoOrNull(),
        query.fromAt(),
        query.toExclusive(),
        true, // cột của chính mình: không tự lọc
        query.totalDiffsForIn(),
        query.noteFilterOff(),
        query.notesForIn(),
        query.paymentDateFilterOff(),
        query.paymentDatesForIn(),
        query.partnerFilterOff(),
        query.partnersForIn());
  }

  private List<String> distinctNotes(SupplierCostRecordQuery query) {
    return recordRepository.findDistinctNotes(
        query.jobId(),
        query.orderIdOrNull(),
        query.packageIdOrNull(),
        query.status(),
        query.invoiceNoOrNull(),
        query.fromAt(),
        query.toExclusive(),
        query.totalDiffFilterOff(),
        query.totalDiffsForIn(),
        true,
        query.notesForIn(),
        query.paymentDateFilterOff(),
        query.paymentDatesForIn(),
        query.partnerFilterOff(),
        query.partnersForIn());
  }

  private List<LocalDate> distinctPaymentDates(SupplierCostRecordQuery query) {
    return recordRepository
        .findDistinctPaymentDates(
            query.jobId(),
            query.orderIdOrNull(),
            query.packageIdOrNull(),
            query.status(),
            query.invoiceNoOrNull(),
            query.fromAt(),
            query.toExclusive(),
            query.totalDiffFilterOff(),
            query.totalDiffsForIn(),
            query.noteFilterOff(),
            query.notesForIn(),
            true,
            query.paymentDatesForIn(),
            query.partnerFilterOff(),
            query.partnersForIn())
        .stream()
        .map(SupplierCostRecordRepository.PaymentDayRow::getDay)
        .toList();
  }

  private List<String> distinctPartners(SupplierCostRecordQuery query) {
    return recordRepository.findDistinctPartners(
        query.jobId(),
        query.orderIdOrNull(),
        query.packageIdOrNull(),
        query.status(),
        query.invoiceNoOrNull(),
        query.fromAt(),
        query.toExclusive(),
        query.totalDiffFilterOff(),
        query.totalDiffsForIn(),
        query.noteFilterOff(),
        query.notesForIn(),
        query.paymentDateFilterOff(),
        query.paymentDatesForIn(),
        true,
        query.partnersForIn());
  }

  @Override
  @Transactional(readOnly = true)
  public List<String> invoiceNos(UUID jobId) {
    return recordRepository.findInvoiceNos(jobId);
  }

  @Override
  @Transactional(readOnly = true)
  public byte[] exportCsv(SupplierCostRecordQuery query) {
    // Cùng sort với bảng để dòng của một package nằm liền nhau (writer gộp ô theo thứ tự này).
    Pageable pageable = Pageable.unpaged(Sort.by("packageId").ascending().and(Sort.by("id")));
    List<SupplierCostRecord> records =
        recordRepository
            .search(
                query.jobId(),
                query.orderIdOrNull(),
                query.packageIdOrNull(),
                query.status(),
                query.invoiceNoOrNull(),
                query.fromAt(),
                query.toExclusive(),
                query.totalDiffFilterOff(),
                query.totalDiffsForIn(),
                query.noteFilterOff(),
                query.notesForIn(),
                query.paymentDateFilterOff(),
                query.paymentDatesForIn(),
                query.partnerFilterOff(),
                query.partnersForIn(),
                pageable)
            .getContent();
    return SupplierCostCsvWriter.write(records);
  }

  /** Hàng TỔNG: gom theo package trước (giá trị package lặp trên mọi dòng) rồi cộng các package. */
  private SupplierCostTotals totalsOf(SupplierCostRecordQuery query) {
    List<PackageTotals> packages =
        recordRepository.findPackageTotals(
            query.jobId(),
            query.orderIdOrNull(),
            query.packageIdOrNull(),
            query.status(),
            query.invoiceNoOrNull(),
            query.fromAt(),
            query.toExclusive(),
            query.totalDiffFilterOff(),
            query.totalDiffsForIn(),
            query.noteFilterOff(),
            query.notesForIn(),
            query.paymentDateFilterOff(),
            query.paymentDatesForIn(),
            query.partnerFilterOff(),
            query.partnersForIn());
    return new SupplierCostTotals(
        sum(packages, PackageTotals::getSelfBase),
        sum(packages, PackageTotals::getSelfShip),
        sum(packages, PackageTotals::getSelfLabel),
        sum(packages, PackageTotals::getSelfTax),
        sum(packages, PackageTotals::getPkgSelfBase),
        sum(packages, PackageTotals::getPkgSelfShip),
        sum(packages, PackageTotals::getPkgSelfLabel),
        sum(packages, PackageTotals::getPkgSelfTax),
        sum(packages, PackageTotals::getPkgSelfTotal),
        sum(packages, PackageTotals::getBaseCost),
        sum(packages, PackageTotals::getShippingFee),
        sum(packages, PackageTotals::getLabelFee),
        sum(packages, PackageTotals::getTaxCost),
        sum(packages, PackageTotals::getTotalAmount),
        sum(packages, PackageTotals::getBaseDiff),
        sum(packages, PackageTotals::getShipDiff),
        sum(packages, PackageTotals::getLabelDiff),
        sum(packages, PackageTotals::getTaxDiff),
        sum(packages, PackageTotals::getTotalDiff));
  }

  private static BigDecimal sum(
      List<PackageTotals> packages, Function<PackageTotals, BigDecimal> field) {
    BigDecimal total = BigDecimal.ZERO;
    for (PackageTotals row : packages) {
      BigDecimal value = field.apply(row);
      if (value != null) {
        total = total.add(value);
      }
    }
    return total;
  }

  @Override
  @Transactional
  public void recomputeJob(UUID jobId) {
    SupplierCostImportJob job = get(jobId);
    List<SupplierCostRecord> records =
        recordRepository.findByImportJobIdOrderByPackageIdAscIdAsc(jobId);
    SupplierCostPackageRecalculator.recompute(records);
    recordRepository.saveAll(records);
    job.setRowsTotal(records.size());
    job.setRowsImported(records.size());
    refreshStats(job);
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public WorkshopApplyResult applyWorkshopFile(
      UUID jobId, byte[] content, String sourceFile, boolean recordHistory) {
    SupplierCostImportJob job = get(jobId);
    WorkshopApplyResult result =
        reconService.applyWorkshopFile(jobId, content, sourceFile, recordHistory);
    job.setWorkshopFile(sourceFile);
    job.setWorkshopAppliedAt(Instant.now());
    job.setWorkshopMatched(result.matched());
    job.setWorkshopUnmatched(result.unmatched());
    job.setWorkshopConflicts(cap(String.join(System.lineSeparator(), result.conflicts())));
    refreshStats(job);
    jobRepository.save(job);
    return result;
  }

  /** Sau khi áp file xưởng / bổ sung report: đếm lại package theo trạng thái cho lịch sử đúng. */
  private void refreshStats(SupplierCostImportJob job) {
    int matched = 0;
    int mismatch = 0;
    int missingPrice = 0;
    int noInfo = 0;
    for (Object[] row : recordRepository.countPackagesByStatus(job.getId())) {
      SupplierReconStatus status = (SupplierReconStatus) row[0];
      int count = ((Number) row[1]).intValue();
      switch (status) {
        case MATCHED -> matched = count;
        case MISMATCH -> mismatch = count;
        case MISSING_PRICE -> missingPrice = count;
        default -> noInfo = count;
      }
    }
    job.setPackagesMatched(matched);
    job.setPackagesMismatch(mismatch);
    job.setPackagesMissingPrice(missingPrice);
    job.setPackagesTotal(matched + mismatch + missingPrice + noInfo);
  }

  @Override
  public int appendSaleReport(UUID jobId, byte[] content, String sourceFile) {
    SupplierCostImportJob job = get(jobId);
    int added = reconService.appendSaleReport(content, sourceFile, jobId);
    // Thêm dòng → số dòng và trạng thái package đổi, cập nhật lại thống kê của lần đối soát.
    job.setRowsTotal(job.getRowsTotal() + added);
    job.setRowsImported(job.getRowsImported() + added);
    refreshStats(job);
    jobRepository.save(job);
    return added;
  }

  @Override
  @Transactional
  public void saveNote(UUID jobId, String orderId, String packageId, String note) {
    String typed = note == null ? "" : note.replaceAll("\\s+", " ").trim();
    recordRepository.updateNote(
        jobId, orderId, packageId, withAutoLabel(jobId, orderId, packageId, typed));
  }

  /**
   * Ghép nhãn hệ thống ("refund" / "đã trả và refund") vào TRƯỚC ghi chú kế toán vừa nhập — giống
   * đối soát giá vốn cũ ({@code CostRecordServiceImpl#withAutoLabel}), nên kế toán KHÔNG xoá được
   * nhãn: gõ thêm thì nhãn đứng trước, xoá trắng thì nhãn quay lại.
   *
   * <p>Nhãn suy từ DỮ LIỆU ({@code refund_total_amount} + {@code paid_and_refunded}) chứ không từ
   * chữ trong ghi chú cũ. Nhờ vậy đơn file xưởng đã định nghĩa là refund thì xoá trắng vẫn về đúng
   * nhãn, còn đơn phải trả bình thường bị gõ nhầm chữ "refund" thì xoá là sạch.
   */
  private String withAutoLabel(UUID jobId, String orderId, String packageId, String note) {
    RefundFlags flags = recordRepository.findRefundFlags(jobId, orderId, packageId);
    boolean paidAndRefunded =
        flags != null && flags.getPaidAndRefunded() != null && flags.getPaidAndRefunded() != 0;
    boolean hasRefundAmount = flags != null && flags.getRefundTotalAmount() != null;
    String label = SupplierCostAutoNote.labelFor(paidAndRefunded, hasRefundAmount);
    if (label == null) {
      return note.isEmpty() ? null : note;
    }
    if (note.isEmpty()) {
      return label;
    }
    // Kế toán tự gõ lại nhãn thì không nhân đôi.
    return note.toLowerCase(Locale.ROOT).contains(label.toLowerCase(Locale.ROOT))
        ? note
        : label + " " + note;
  }

  @Override
  @Transactional
  public void rename(UUID id, String name) {
    SupplierCostImportJob job = get(id);
    job.setSourceFile(name);
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void softDelete(UUID id) {
    SupplierCostImportJob job = get(id);
    if (job.isCompleted()) {
      throw new BusinessException(ErrorCode.COST_IMPORT_JOB_COMPLETED);
    }
    if (job.isDeleted()) {
      return; // idempotent
    }
    job.setDeleted(true);
    job.setDeletedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markRunning(UUID id) {
    SupplierCostImportJob job = get(id);
    job.setStatus(CostImportStatus.RUNNING);
    job.setStartedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markSucceeded(UUID id, Summary summary, int rowsTotal, int rowsSkipped) {
    SupplierCostImportJob job = get(id);
    job.setStatus(CostImportStatus.SUCCEEDED);
    job.setRowsTotal(rowsTotal);
    job.setRowsImported(rowsTotal - rowsSkipped);
    job.setRowsSkipped(rowsSkipped);
    if (summary != null) {
      job.setLinesMissingPrice(summary.linesMissingPrice());
    }
    // Đếm package theo trạng thái từ DB thay vì lấy summary của lúc import: worker áp file xưởng
    // TRƯỚC khi gọi hàm này, nên summary (chụp lúc chưa có số xưởng) sẽ báo 0 khớp / 0 lệch. Đọc
    // lại từ record là đúng trong cả 2 ca — có hay không có file xưởng nạp kèm.
    refreshStats(job);
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  @Override
  @Transactional
  public void markFailed(UUID id, String errorMessage) {
    SupplierCostImportJob job = get(id);
    job.setStatus(CostImportStatus.FAILED);
    job.setErrorMessage(capError(errorMessage));
    job.setFinishedAt(Instant.now());
    jobRepository.save(job);
  }

  private static String capError(String s) {
    if (s == null) {
      return null;
    }
    return s.length() <= MAX_ERROR ? s : s.substring(0, MAX_ERROR);
  }

  private static String cap(String s) {
    if (s == null || s.isEmpty()) {
      return null;
    }
    return s.length() <= MAX_TEXT ? s : s.substring(0, MAX_TEXT);
  }
}
