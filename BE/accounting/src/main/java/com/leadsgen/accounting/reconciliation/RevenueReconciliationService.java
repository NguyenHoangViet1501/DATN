package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.dto.LineReconResponse;
import com.leadsgen.accounting.reconciliation.dto.OrderReconPageResponse;
import com.leadsgen.accounting.reconciliation.dto.ReconciliationResponse;
import java.util.List;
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

  /**
   * Đọc snapshot kết quả đối soát đã lưu (order-level, KHÔNG kèm line) — cho trang chi tiết. Lọc
   * theo partner_name khi {@code partner} != null và trạng thái khi {@code status} != null
   * (MATCHED/MISMATCH/MISSING_PRICE).
   */
  OrderReconPageResponse storedResults(
      UUID jobId, int page, int size, String partner, String status);

  /**
   * Đọc snapshot đối soát theo TỪNG DÒNG đã lưu, cho các order ở trang (page,size) — FE ghép theo
   * (order, package, seq, sku) để hiện base/ship/tổng tự tính per-line. Lọc theo partner_name khi
   * {@code partner} != null và trạng thái khi {@code status} != null.
   */
  List<LineReconResponse> storedLineResults(
      UUID jobId, int page, int size, String partner, String status);

  /**
   * Xuất CSV kết quả đối soát (order-level) đã lưu của 1 job. {@code mismatchOnly} = true → chỉ đơn
   * chưa khớp (status != MATCHED). Lọc theo {@code partner} khi != null. Trả bytes CSV (UTF-8, có BOM
   * cho Excel).
   */
  byte[] exportResultsCsv(UUID jobId, String partner, boolean mismatchOnly);
}
