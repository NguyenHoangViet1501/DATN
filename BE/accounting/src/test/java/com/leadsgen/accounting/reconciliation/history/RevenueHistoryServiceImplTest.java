package com.leadsgen.accounting.reconciliation.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.reconciliation.history.calc.HistoryChange;
import com.leadsgen.accounting.reconciliation.history.calc.OrderState;
import com.leadsgen.accounting.reconciliation.history.calc.RevenueSnapshotCodec;
import com.leadsgen.accounting.reconciliation.history.calc.RevenueStateDiff;
import com.leadsgen.accounting.reconciliation.history.calc.RevenueStateDiffTest;
import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryBatch;
import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryKind;
import com.leadsgen.accounting.salereport.SaleReportImportJobRepository;
import com.leadsgen.accounting.salereport.domain.SaleReportImportJob;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RevenueHistoryServiceImplTest {

  private static final UUID JOB = UUID.randomUUID();
  private static final UUID BATCH = UUID.randomUUID();

  @Mock private RevenueHistoryBatchRepository batchRepository;
  @Mock private SaleReportImportJobRepository jobRepository;
  @Mock private RevenueStateStore store;
  @InjectMocks private RevenueHistoryServiceImpl service;

  private SaleReportImportJob job;
  private OrderState afterA;

  @BeforeEach
  void setUp() {
    job = new SaleReportImportJob();
    job.setId(JOB);
    afterA = RevenueStateDiffTest.state("A", "MATCHED", "12.50", 1, "12.50");
  }

  private RevenueHistoryBatch batch(String afterHash) {
    OrderState beforeA = RevenueStateDiffTest.state("A", "MISMATCH", "10.00", 1, "10.00");
    var snapshot = new RevenueSnapshotCodec.Snapshot(List.of(beforeA), List.of(9L), Map.of("A", afterHash));
    return RevenueHistoryBatch.builder()
        .id(BATCH)
        .jobId(JOB)
        .kind(RevenueHistoryKind.LINE_CORRECTION)
        .snapshot(RevenueSnapshotCodec.encodeSnapshot(snapshot))
        .changes(
            RevenueSnapshotCodec.encodeChanges(
                List.of(
                    new HistoryChange("A", "STATUS", "MISMATCH", "MATCHED"),
                    new HistoryChange("B", "STATUS", "MISMATCH", "MATCHED"))))
        .build();
  }

  private void givenRevocable(RevenueHistoryBatch b) {
    when(jobRepository.findById(JOB)).thenReturn(Optional.of(job));
    when(batchRepository.findByIdAndJobId(BATCH, JOB)).thenReturn(Optional.of(b));
  }

  @Test
  void thuHoi_traDonVeTruocDot_goRemake_vaDanhDauDaThuHoi() {
    RevenueHistoryBatch b = batch(RevenueStateDiff.hash(afterA));
    givenRevocable(b);
    when(batchRepository.findLatestActiveId(JOB)).thenReturn(Optional.of(BATCH));
    when(store.readOrders(eq(JOB), anyCollection())).thenReturn(Map.of("A", afterA));

    var res = service.revoke(JOB, BATCH);

    assertThat(res.ordersRestored()).isEqualTo(1);
    assertThat(res.remakesRemoved()).isEqualTo(1);
    verify(store).restore(eq(JOB), any());
    verify(store).deleteRemakes(List.of(9L));
    assertThat(b.getRevokedAt()).isNotNull();
  }

  @Test
  void thuHoi_donDaBiSuaTiep_thiChan_vaLietKeDon() {
    givenRevocable(batch(RevenueStateDiff.hash(afterA)));
    when(batchRepository.findLatestActiveId(JOB)).thenReturn(Optional.of(BATCH));
    OrderState editedAgain = RevenueStateDiffTest.state("A", "MATCHED", "13.00", 1, "13.00");
    when(store.readOrders(eq(JOB), anyCollection())).thenReturn(Map.of("A", editedAgain));

    assertThatThrownBy(() -> service.revoke(JOB, BATCH))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("A")
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.REVENUE_HISTORY_NOT_REVOCABLE);
    verify(store, never()).restore(any(), any());
  }

  @Test
  void thuHoi_khongPhaiDotMoiNhat_thiChan() {
    givenRevocable(batch("x"));
    when(batchRepository.findLatestActiveId(JOB)).thenReturn(Optional.of(UUID.randomUUID()));

    assertThatThrownBy(() -> service.revoke(JOB, BATCH)).hasMessageContaining("mới nhất");
    verify(store, never()).restore(any(), any());
  }

  @Test
  void thuHoi_kyDaHoanThanh_thiChan() {
    job.setCompleted(true);
    givenRevocable(batch("x"));

    assertThatThrownBy(() -> service.revoke(JOB, BATCH)).hasMessageContaining("hoàn thành");
  }

  @Test
  void thuHoi_dotDaThuHoi_thiKhongLamGi() {
    RevenueHistoryBatch b = batch("x");
    b.setRevokedAt(java.time.Instant.now());
    givenRevocable(b);

    assertThat(service.revoke(JOB, BATCH).ordersRestored()).isZero();
    verify(store, never()).restore(any(), any());
  }

  @Test
  void xemThayDoi_locTheoOrderId_vaPhanTrang() {
    when(batchRepository.findByIdAndJobId(BATCH, JOB)).thenReturn(Optional.of(batch("x")));

    var all = service.changes(JOB, BATCH, null, 0, 1);
    var filtered = service.changes(JOB, BATCH, " b ", 0, 50);

    assertThat(all.totalElements()).isEqualTo(2);
    assertThat(all.totalPages()).isEqualTo(2);
    assertThat(all.items()).hasSize(1);
    assertThat(filtered.items()).extracting(HistoryChange::orderId).containsExactly("B");
  }
}
