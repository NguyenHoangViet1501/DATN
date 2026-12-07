package com.leadsgen.accounting.reconciliation.history;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.leadsgen.accounting.reconciliation.OrderReconciliationLineResultRepository;
import com.leadsgen.accounting.reconciliation.OrderReconciliationResultRepository;
import com.leadsgen.accounting.reconciliation.RemadePackageRepository;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationLineResult;
import com.leadsgen.accounting.reconciliation.domain.OrderReconciliationResult;
import com.leadsgen.accounting.reconciliation.domain.RemadePackage;
import com.leadsgen.accounting.reconciliation.history.calc.OrderState;
import com.leadsgen.accounting.reconciliation.history.calc.RevenueSnapshotCodec;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Đọc / ghi lại trạng thái kết quả đối soát doanh thu phục vụ lịch sử thay đổi.
 *
 * <p>Mọi bản đọc được chép ngay ra JSON ({@link OrderState}) — entity vẫn do JPA quản lý, thao tác
 * chạy sau đó sửa entity thì bản chụp "trước" vẫn giữ nguyên giá trị cũ.
 */
@Component
@RequiredArgsConstructor
class RevenueStateStore {

  /** Kích thước lô của mệnh đề IN — tránh câu SQL quá dài khi đợt đổi hàng nghìn đơn. */
  private static final int CHUNK = 1000;

  private final OrderReconciliationResultRepository resultRepository;
  private final OrderReconciliationLineResultRepository lineRepository;
  private final RemadePackageRepository remadeRepository;
  private final EntityManager entityManager;

  Map<String, OrderState> readJob(UUID jobId) {
    return assemble(resultRepository.findByJobId(jobId), lineRepository.findByJobId(jobId));
  }

  Map<String, OrderState> readOrders(UUID jobId, Collection<String> orderIds) {
    List<OrderReconciliationResult> results = new ArrayList<>();
    List<OrderReconciliationLineResult> lines = new ArrayList<>();
    for (List<String> chunk : chunks(orderIds)) {
      results.addAll(resultRepository.findByJobIdAndOrderIdIn(jobId, chunk));
      lines.addAll(
          lineRepository.findByJobIdAndOrderIdInOrderByOrderIdAscPackageIdAscShippingSeqAsc(jobId, chunk));
    }
    return assemble(results, lines);
  }

  Set<Long> remakeIds(UUID jobId) {
    return remadeRepository.findByJobId(jobId).stream().map(RemadePackage::getId).collect(Collectors.toSet());
  }

  /**
   * Đẩy mọi thay đổi đang chờ xuống DB rồi bỏ cache JPA — bản đọc tiếp theo lấy đúng giá trị trong DB
   * (cùng độ chính xác số thập phân với bản chụp trước, nên so sánh không báo đổi giả).
   */
  void flushAndClear() {
    entityManager.flush();
    entityManager.clear();
  }

  /** Ghi đè trạng thái hiện tại của các đơn bằng bản chụp (đơn {@code absent} = xoá hẳn). */
  void restore(UUID jobId, List<OrderState> states) {
    flushAndClear();
    List<String> ids = states.stream().map(OrderState::orderId).toList();
    for (List<String> chunk : chunks(ids)) {
      lineRepository.deleteByJobIdAndOrderIdIn(jobId, chunk);
      resultRepository.deleteByJobIdAndOrderIdIn(jobId, chunk);
    }
    entityManager.clear();
    List<OrderReconciliationResult> results = new ArrayList<>();
    List<OrderReconciliationLineResult> lines = new ArrayList<>();
    for (OrderState s : states) {
      if (s.exists()) {
        OrderReconciliationResult r = RevenueSnapshotCodec.fromNode(s.order(), OrderReconciliationResult.class);
        r.setId(null);
        results.add(r);
      }
      for (ObjectNode n : s.lines()) {
        OrderReconciliationLineResult l = RevenueSnapshotCodec.fromNode(n, OrderReconciliationLineResult.class);
        l.setId(null);
        lines.add(l);
      }
    }
    resultRepository.saveAll(results);
    lineRepository.saveAll(lines);
  }

  void deleteRemakes(List<Long> ids) {
    if (!ids.isEmpty()) {
      remadeRepository.deleteAllByIdInBatch(ids);
    }
  }

  private static Map<String, OrderState> assemble(
      List<OrderReconciliationResult> results, List<OrderReconciliationLineResult> lines) {
    Map<String, List<ObjectNode>> linesByOrder = new HashMap<>();
    for (OrderReconciliationLineResult l : lines) {
      linesByOrder.computeIfAbsent(l.getOrderId(), k -> new ArrayList<>()).add(RevenueSnapshotCodec.toNode(l));
    }
    Map<String, OrderState> out = new HashMap<>();
    for (OrderReconciliationResult r : results) {
      out.put(
          r.getOrderId(),
          new OrderState(r.getOrderId(), RevenueSnapshotCodec.toNode(r), linesByOrder.remove(r.getOrderId())));
    }
    // Dòng không có kết quả cấp đơn (không nên xảy ra) vẫn giữ để thu hồi trả về đúng như cũ.
    linesByOrder.forEach((orderId, ls) -> out.put(orderId, new OrderState(orderId, null, ls)));
    return out;
  }

  private static List<List<String>> chunks(Collection<String> ids) {
    List<String> all = new ArrayList<>(ids);
    List<List<String>> out = new ArrayList<>();
    for (int i = 0; i < all.size(); i += CHUNK) {
      out.add(all.subList(i, Math.min(i + CHUNK, all.size())));
    }
    return out;
  }
}
