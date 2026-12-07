package com.leadsgen.accounting.reconciliation.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.reconciliation.history.calc.RevenueSnapshotCodec;
import com.leadsgen.accounting.reconciliation.history.calc.RevenueStateDiffTest;
import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryBatch;
import com.leadsgen.accounting.reconciliation.history.domain.RevenueHistoryKind;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RevenueHistoryRecorderTest {

  private static final UUID JOB = UUID.randomUUID();

  @Mock private RevenueStateStore store;
  @Mock private RevenueHistoryBatchRepository batchRepository;
  @InjectMocks private RevenueHistoryRecorder recorder;

  @Test
  void thaoTacKhongDoiGi_thiKhongGhiLichSu_vanTraKetQua() {
    var same = Map.of("A", RevenueStateDiffTest.state("A", "MATCHED", "10.00", 1, "10.00"));
    when(store.readJob(JOB)).thenReturn(same, same);
    when(store.remakeIds(JOB)).thenReturn(Set.of(), Set.of());

    int result = recorder.record(JOB, RevenueHistoryKind.PAYMENT_HISTORY, "p.csv", () -> 0);

    assertThat(result).isZero();
    verify(batchRepository, never()).save(any());
  }

  @Test
  void coDonDoi_vaRemakeMoi_thiGhiMotDot_chiChuaDonDoi() {
    var before =
        Map.of(
            "A", RevenueStateDiffTest.state("A", "MISMATCH", "10.00", 1, "10.00"),
            "B", RevenueStateDiffTest.state("B", "MATCHED", "5.00", 2, "5.00"));
    var after =
        Map.of(
            "A", RevenueStateDiffTest.state("A", "MATCHED", "12.00", 1, "12.00"),
            "B", RevenueStateDiffTest.state("B", "MATCHED", "5.00", 2, "5.00"));
    when(store.readJob(JOB)).thenReturn(before, after);
    when(store.remakeIds(JOB)).thenReturn(Set.of(1L), Set.of(1L, 2L));

    recorder.record(JOB, RevenueHistoryKind.REMAKE, "remake.csv", () -> 1);

    ArgumentCaptor<RevenueHistoryBatch> captor = ArgumentCaptor.forClass(RevenueHistoryBatch.class);
    verify(batchRepository).save(captor.capture());
    RevenueHistoryBatch b = captor.getValue();
    assertThat(b.getKind()).isEqualTo(RevenueHistoryKind.REMAKE);
    assertThat(b.getSourceFile()).isEqualTo("remake.csv");
    assertThat(b.getOrdersChanged()).isEqualTo(1);
    assertThat(b.getOrdersMatchedAfter()).isEqualTo(1);
    assertThat(b.getRemakesAdded()).isEqualTo(1);
    var snapshot = RevenueSnapshotCodec.decodeSnapshot(b.getSnapshot());
    assertThat(snapshot.before()).extracting(s -> s.orderId()).containsExactly("A");
    assertThat(snapshot.addedRemakeIds()).containsExactly(2L);
    verify(store).flushAndClear();
  }
}
