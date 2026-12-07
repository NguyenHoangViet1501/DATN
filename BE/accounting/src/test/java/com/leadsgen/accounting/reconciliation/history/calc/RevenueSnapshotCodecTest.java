package com.leadsgen.accounting.reconciliation.history.calc;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationLineResult;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RevenueSnapshotCodecTest {

  @Test
  void entity_quaJsonVaQuayLai_giuNguyenGiaTri() {
    UUID job = UUID.randomUUID();
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .id(7L)
            .jobId(job)
            .orderId("A1")
            .sellerTier(3)
            .paymentDate(LocalDateTime.of(2026, 9, 3, 5, 2))
            .baseSelf(new BigDecimal("12.50"))
            .status("MISMATCH")
            .tierEdited(true)
            .createdAt(Instant.parse("2026-09-03T05:02:00Z"))
            .build();

    OrderReconciliationResult back =
        RevenueSnapshotCodec.fromNode(RevenueSnapshotCodec.toNode(order), OrderReconciliationResult.class);

    assertThat(back.getJobId()).isEqualTo(job);
    assertThat(back.getPaymentDate()).isEqualTo(order.getPaymentDate());
    assertThat(back.getBaseSelf()).isEqualByComparingTo("12.50");
    assertThat(back.getBaseSelf().scale()).isEqualTo(2);
    assertThat(back.isTierEdited()).isTrue();
    assertThat(back.getSellerTier()).isEqualTo(3);
  }

  @Test
  void snapshotVaDanhSachThayDoi_nenRoiGiaiNen() {
    OrderState s =
        new OrderState(
            "A1",
            RevenueSnapshotCodec.toNode(OrderReconciliationResult.builder().orderId("A1").status("MATCHED").build()),
            List.of(
                RevenueSnapshotCodec.toNode(
                    OrderReconciliationLineResult.builder().orderId("A1").sku("SKU-1").build())));
    var snapshot =
        new RevenueSnapshotCodec.Snapshot(List.of(s, OrderState.absent("B2")), List.of(5L, 6L), Map.of("A1", "h"));

    var back = RevenueSnapshotCodec.decodeSnapshot(RevenueSnapshotCodec.encodeSnapshot(snapshot));

    assertThat(back.before()).hasSize(2);
    assertThat(RevenueStateDiff.hash(back.before().get(0))).isEqualTo(RevenueStateDiff.hash(s));
    assertThat(back.before().get(1).exists()).isFalse();
    assertThat(back.addedRemakeIds()).containsExactly(5L, 6L);
    assertThat(back.afterHashes()).containsEntry("A1", "h");

    List<HistoryChange> changes = List.of(new HistoryChange("A1", "STATUS", null, "MATCHED"));
    assertThat(RevenueSnapshotCodec.decodeChanges(RevenueSnapshotCodec.encodeChanges(changes))).isEqualTo(changes);
  }
}
