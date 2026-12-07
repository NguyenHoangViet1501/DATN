package com.leadsgen.accounting.reconciliation.history.calc;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationLineResult;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

public class RevenueStateDiffTest {

  private static final UUID JOB = UUID.randomUUID();

  public static OrderState state(String orderId, String status, String base, long id, String... lineBases) {
    OrderReconciliationResult order =
        OrderReconciliationResult.builder()
            .id(id)
            .jobId(JOB)
            .orderId(orderId)
            .status(status)
            .baseSelf(new BigDecimal(base))
            .buyerPaidSelf(new BigDecimal(base))
            .build();
    List<ObjectNode> lines =
        java.util.Arrays.stream(lineBases)
            .map(
                b ->
                    RevenueSnapshotCodec.toNode(
                        OrderReconciliationLineResult.builder()
                            .id(id * 10)
                            .jobId(JOB)
                            .orderId(orderId)
                            .packageId("P1")
                            .baseSelf(new BigDecimal(b))
                            .build()))
            .toList();
    return new OrderState(orderId, RevenueSnapshotCodec.toNode(order), lines);
  }

  @Test
  void khongDoi_thiKhongCoThayDoi_kéCaKhiIdVaThoiDiemTaoKhac() {
    var before = Map.of("A", state("A", "MISMATCH", "10.00", 1, "10.00"));
    // Tính lại: dòng bị xoá rồi ghi lại → id mới nhưng số y hệt.
    var after = Map.of("A", state("A", "MISMATCH", "10.00", 99, "10.00"));

    RevenueStateDiff.Result r = RevenueStateDiff.diff(before, after);

    assertThat(r.changedOrderIds()).isEmpty();
    assertThat(r.changes()).isEmpty();
  }

  @Test
  void doiTrangThaiVaBase_thiGhiTungTruong_vaDemDonKhopSau() {
    var before = Map.of("A", state("A", "MISMATCH", "10.00", 1, "10.00"));
    var after = Map.of("A", state("A", "MATCHED", "12.50", 1, "12.50"));

    RevenueStateDiff.Result r = RevenueStateDiff.diff(before, after);

    assertThat(r.changedOrderIds()).containsExactly("A");
    assertThat(r.changes())
        .containsExactly(
            new HistoryChange("A", "STATUS", "MISMATCH", "MATCHED"),
            new HistoryChange("A", "BASE", "10.00", "12.50"),
            new HistoryChange("A", "TOTAL", "10.00", "12.50"));
    assertThat(r.ordersMatchedAfter()).isEqualTo(1);
    assertThat(r.afterHashes()).containsKey("A");
  }

  @Test
  void soCungGiaTriKhacScale_khongTinhLaDoi() {
    var before = Map.of("A", state("A", "MATCHED", "10.0", 1, "10.00"));
    var after = Map.of("A", state("A", "MATCHED", "10.00", 1, "10.00"));

    // Mã băm khác (scale khác) nên đơn vẫn được ghi nhận, nhưng không có trường tổng nào đổi giá trị.
    RevenueStateDiff.Result r = RevenueStateDiff.diff(before, after);

    assertThat(r.changes()).extracting(HistoryChange::field).doesNotContain("BASE", "TOTAL");
  }

  @Test
  void chiDoiDong_thiGhiMucLines() {
    var before = Map.of("A", state("A", "MATCHED", "10.00", 1, "10.00"));
    var after = Map.of("A", state("A", "MATCHED", "10.00", 1, "10.00", "0.00"));

    RevenueStateDiff.Result r = RevenueStateDiff.diff(before, after);

    assertThat(r.changes()).containsExactly(new HistoryChange("A", "LINES", "1 dòng", "2 dòng"));
  }

  @Test
  void donMoiVaDonBiXoa() {
    var before = Map.of("OLD", state("OLD", "MISMATCH", "5.00", 1));
    var after = Map.of("NEW", state("NEW", "MATCHED", "7.00", 2));

    RevenueStateDiff.Result r = RevenueStateDiff.diff(before, after);

    assertThat(r.changedOrderIds()).containsExactly("NEW", "OLD");
    assertThat(r.changes())
        .contains(
            new HistoryChange("NEW", "STATUS", null, "MATCHED"),
            new HistoryChange("OLD", "STATUS", "MISMATCH", null));
    assertThat(RevenueStateDiff.hash(OrderState.absent("OLD"))).isEqualTo(r.afterHashes().get("OLD"));
  }
}
