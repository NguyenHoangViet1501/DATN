package com.leadsgen.accounting.reconciliation.history;

import com.leadsgen.accounting.reconciliation.history.calc.OrderState;
import com.leadsgen.accounting.reconciliation.history.calc.RevenueSnapshotCodec;
import com.leadsgen.accounting.reconciliation.history.calc.RevenueStateDiff;
import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryBatch;
import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryKind;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bọc 1 thao tác thay đổi kỳ đối soát: chụp trạng thái kỳ → chạy thao tác → chụp lại → ghi 1 đợt
 * lịch sử gồm các đơn có thay đổi. Phải chạy TRONG giao dịch của người gọi: thao tác lỗi thì cả thay
 * đổi lẫn lịch sử cùng rollback.
 */
@Component
@RequiredArgsConstructor
class RevenueHistoryRecorder {

  private static final Logger log = LoggerFactory.getLogger(RevenueHistoryRecorder.class);

  private final RevenueStateStore store;
  private final RevenueHistoryBatchRepository batchRepository;

  @Transactional(propagation = Propagation.MANDATORY)
  public <T> T record(UUID jobId, RevenueHistoryKind kind, String sourceFile, Supplier<T> action) {
    Map<String, OrderState> before = store.readJob(jobId);
    Set<Long> remakesBefore = store.remakeIds(jobId);

    T result = action.get();

    store.flushAndClear();
    Map<String, OrderState> after = store.readJob(jobId);
    List<Long> addedRemakes =
        store.remakeIds(jobId).stream().filter(id -> !remakesBefore.contains(id)).sorted().toList();
    RevenueStateDiff.Result diff = RevenueStateDiff.diff(before, after);
    if (diff.changedOrderIds().isEmpty() && addedRemakes.isEmpty()) {
      return result; // thao tác không đổi gì (vd file không khớp đơn nào) → không có gì để thu hồi
    }

    List<OrderState> beforeStates =
        diff.changedOrderIds().stream().map(id -> before.getOrDefault(id, OrderState.absent(id))).toList();
    batchRepository.save(
        RevenueHistoryBatch.builder()
            .jobId(jobId)
            .kind(kind)
            .sourceFile(sourceFile)
            .ordersChanged(diff.changedOrderIds().size())
            .changesCount(diff.changes().size())
            .ordersMatchedAfter(diff.ordersMatchedAfter())
            .remakesAdded(addedRemakes.size())
            .snapshot(
                RevenueSnapshotCodec.encodeSnapshot(
                    new RevenueSnapshotCodec.Snapshot(beforeStates, addedRemakes, diff.afterHashes())))
            .changes(RevenueSnapshotCodec.encodeChanges(diff.changes()))
            .createdBy(CurrentActor.email())
            .build());
    log.info(
        "Ghi lịch sử {} cho kỳ đối soát {}: {} đơn thay đổi",
        kind,
        jobId,
        diff.changedOrderIds().size());
    return result;
  }
}
