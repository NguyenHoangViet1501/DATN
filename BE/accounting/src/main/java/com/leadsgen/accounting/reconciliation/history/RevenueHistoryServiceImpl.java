package com.leadsgen.accounting.reconciliation.history;

import com.leadsgen.accounting.reconciliation.history.calc.HistoryChange;
import com.leadsgen.accounting.reconciliation.history.calc.OrderState;
import com.leadsgen.accounting.reconciliation.history.calc.RevenueSnapshotCodec;
import com.leadsgen.accounting.reconciliation.history.calc.RevenueStateDiff;
import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryBatch;
import com.leadsgen.accounting.reconciliation.history.dto.RevenueHistoryBatchResponse;
import com.leadsgen.accounting.reconciliation.history.dto.RevenueHistoryChangePageResponse;
import com.leadsgen.accounting.reconciliation.history.dto.RevenueRevokeResponse;
import com.leadsgen.accounting.salereport.SaleReportImportJobRepository;
import com.leadsgen.accounting.salereport.domain.SaleReportImportJob;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RevenueHistoryServiceImpl implements RevenueHistoryService {

  private static final Logger log = LoggerFactory.getLogger(RevenueHistoryServiceImpl.class);

  /** §1.10: chặn size lớn. */
  private static final int MAX_PAGE_SIZE = 100;

  /** Số đơn tối đa liệt kê trong thông báo "đơn đã bị sửa tiếp". */
  private static final int MAX_LISTED_ORDERS = 10;

  private final RevenueHistoryBatchRepository batchRepository;
  private final SaleReportImportJobRepository jobRepository;
  private final RevenueStateStore store;

  @Override
  @Transactional(readOnly = true)
  public List<RevenueHistoryBatchResponse> list(UUID jobId) {
    SaleReportImportJob job = activeJob(jobId);
    UUID latest = job.isCompleted() ? null : batchRepository.findLatestActiveId(jobId).orElse(null);
    return batchRepository.findSummariesByJobId(jobId).stream()
        .map(
            b ->
                new RevenueHistoryBatchResponse(
                    b.getId(),
                    b.getKind(),
                    b.getSourceFile(),
                    b.getOrdersChanged(),
                    b.getChangesCount(),
                    b.getOrdersMatchedAfter(),
                    b.getRemakesAdded(),
                    b.getCreatedBy(),
                    b.getCreatedAt(),
                    b.getRevokedAt(),
                    b.getRevokedBy(),
                    b.getId().equals(latest)))
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public RevenueHistoryChangePageResponse changes(
      UUID jobId, UUID batchId, String orderId, int page, int size) {
    int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
    int safePage = Math.max(page, 0);
    String keyword = orderId == null ? "" : orderId.trim().toLowerCase(Locale.ROOT);
    List<HistoryChange> all =
        RevenueSnapshotCodec.decodeChanges(batch(jobId, batchId).getChanges()).stream()
            .filter(c -> keyword.isEmpty() || c.orderId().toLowerCase(Locale.ROOT).contains(keyword))
            .toList();
    int from = Math.min(safePage * safeSize, all.size());
    int to = Math.min(from + safeSize, all.size());
    int totalPages = (all.size() + safeSize - 1) / safeSize;
    return new RevenueHistoryChangePageResponse(
        all.subList(from, to), safePage, safeSize, all.size(), totalPages);
  }

  @Override
  @Transactional
  public RevenueRevokeResponse revoke(UUID jobId, UUID batchId) {
    SaleReportImportJob job = activeJob(jobId);
    RevenueHistoryBatch batch = batch(jobId, batchId);
    if (batch.getRevokedAt() != null) {
      return new RevenueRevokeResponse(0, 0); // đã thu hồi — gọi lại không làm gì (idempotent)
    }
    if (job.isCompleted()) {
      throw notRevocable("Kỳ đối soát đã hoàn thành — không thu hồi được.");
    }
    if (!batchRepository.findLatestActiveId(jobId).map(batchId::equals).orElse(false)) {
      throw notRevocable("Chỉ thu hồi được đợt mới nhất — hãy thu hồi các đợt sau đợt này trước.");
    }

    RevenueSnapshotCodec.Snapshot snapshot = RevenueSnapshotCodec.decodeSnapshot(batch.getSnapshot());
    assertUntouchedSince(jobId, snapshot);
    store.restore(jobId, snapshot.before());
    store.deleteRemakes(snapshot.addedRemakeIds());

    batch.setRevokedAt(Instant.now());
    batch.setRevokedBy(CurrentActor.email());
    batchRepository.save(batch);
    log.warn("Thu hồi đợt lịch sử {} ({}) của kỳ đối soát {}", batchId, batch.getKind(), jobId);
    return new RevenueRevokeResponse(snapshot.before().size(), snapshot.addedRemakeIds().size());
  }

  /** Đơn nào đã bị thay đổi tiếp sau đợt (không còn đúng trạng thái "sau đợt") thì chặn thu hồi. */
  private void assertUntouchedSince(UUID jobId, RevenueSnapshotCodec.Snapshot snapshot) {
    Map<String, String> expected = snapshot.afterHashes();
    Map<String, OrderState> current = store.readOrders(jobId, expected.keySet());
    List<String> touched =
        expected.entrySet().stream()
            .filter(
                e ->
                    !RevenueStateDiff.hash(current.getOrDefault(e.getKey(), OrderState.absent(e.getKey())))
                        .equals(e.getValue()))
            .map(Map.Entry::getKey)
            .sorted()
            .toList();
    if (!touched.isEmpty()) {
      String listed = String.join(", ", touched.subList(0, Math.min(MAX_LISTED_ORDERS, touched.size())));
      String more = touched.size() > MAX_LISTED_ORDERS ? " … (" + touched.size() + " đơn)" : "";
      throw notRevocable("Các đơn đã bị thay đổi sau đợt này nên không thu hồi được: " + listed + more);
    }
  }

  private SaleReportImportJob activeJob(UUID jobId) {
    return jobRepository
        .findById(jobId)
        .filter(j -> !j.isDeleted())
        .orElseThrow(() -> new BusinessException(ErrorCode.SALE_REPORT_IMPORT_JOB_NOT_FOUND));
  }

  private RevenueHistoryBatch batch(UUID jobId, UUID batchId) {
    return batchRepository
        .findByIdAndJobId(batchId, jobId)
        .orElseThrow(() -> new BusinessException(ErrorCode.REVENUE_HISTORY_NOT_FOUND));
  }

  private static BusinessException notRevocable(String message) {
    return new BusinessException(ErrorCode.REVENUE_HISTORY_NOT_REVOCABLE, message);
  }
}
