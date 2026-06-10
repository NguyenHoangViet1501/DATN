package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.dto.OrderReconPageResponse;
import com.leadsgen.accounting.reconciliation.dto.ReconciliationResponse;
import java.util.UUID;

/** Tính doanh thu + đối soát từng order (B1) cho 1 lần import Sale report. */
public interface RevenueReconciliationService {

  /** Tính LIVE (kèm chi tiết line) — dùng cho đối soát nhanh. */
  ReconciliationResponse reconcile(UUID jobId, int page, int size);

  /**
   * Tính TẤT CẢ order của job rồi GHI snapshot vào order_reconciliation_results (đóng băng kết quả).
   * Idempotent: xoá snapshot cũ của job rồi ghi lại. Gọi sau khi import xong.
   */
  void reconcileAndPersist(UUID jobId);

  /** Đọc snapshot kết quả đối soát đã lưu (order-level, KHÔNG kèm line) — cho trang chi tiết. */
  OrderReconPageResponse storedResults(UUID jobId, int page, int size);
}
