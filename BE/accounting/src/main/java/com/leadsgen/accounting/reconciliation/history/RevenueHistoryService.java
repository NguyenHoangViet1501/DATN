package com.leadsgen.accounting.reconciliation.history;

import com.leadsgen.accounting.reconciliation.history.dto.RevenueHistoryBatchResponse;
import com.leadsgen.accounting.reconciliation.history.dto.RevenueHistoryChangePageResponse;
import com.leadsgen.accounting.reconciliation.history.dto.RevenueRevokeResponse;
import java.util.List;
import java.util.UUID;

/** Tab "Lịch sử" của kỳ đối soát doanh thu: xem các đợt thay đổi, chi tiết và thu hồi. */
public interface RevenueHistoryService {

  /** Các đợt của kỳ, mới nhất trước. */
  List<RevenueHistoryBatchResponse> list(UUID jobId);

  /**
   * Thay đổi của 1 đợt theo trang.
   *
   * @param orderId lọc theo Order ID (chứa, không phân biệt hoa thường); rỗng = tất cả
   */
  RevenueHistoryChangePageResponse changes(UUID jobId, UUID batchId, String orderId, int page, int size);

  /**
   * Thu hồi 1 đợt: trả các đơn bị đợt đó thay đổi về đúng trạng thái trước đợt và gỡ package remade
   * do đợt thêm. Chỉ đợt chưa thu hồi mới nhất, kỳ chưa hoàn thành, và các đơn chưa bị sửa tiếp.
   */
  RevenueRevokeResponse revoke(UUID jobId, UUID batchId);
}
