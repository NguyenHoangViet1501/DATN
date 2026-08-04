package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.dto.FactorySummaryResponse;
import com.leadsgen.accounting.reconciliation.dto.LineCorrectionSummary;
import com.leadsgen.accounting.reconciliation.dto.LineReconResponse;
import com.leadsgen.accounting.reconciliation.dto.OrderReconPageResponse;
import com.leadsgen.accounting.reconciliation.dto.PaymentDateRange;
import com.leadsgen.accounting.reconciliation.dto.ReconciliationResponse;
import com.leadsgen.accounting.reconciliation.dto.RepriceSummary;
import com.leadsgen.accounting.reconciliation.dto.SellerSummaryResponse;
import com.leadsgen.accounting.reconciliation.dto.SellerDailySummaryResponse;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Tính doanh thu + đối soát từng order (B1) cho 1 lần import Sale report. */
public interface RevenueReconciliationService {

  /** Tính LIVE (kèm chi tiết line) — dùng cho đối soát nhanh. */
  ReconciliationResponse reconcile(UUID jobId, int page, int size);

  /**
   * Đếm số ĐƠN theo trạng thái đối soát cho tập job (job_id → status → count) — cho thẻ lịch sử
   * import hiển thị bao nhiêu khớp/lệch. Job chưa đối soát → không có trong map.
   */
  Map<UUID, Map<String, Long>> countStatusByJob(Collection<UUID> jobIds);

  /**
   * Tính TẤT CẢ order của job rồi GHI snapshot vào order_reconciliation_results (đóng băng kết
   * quả). Idempotent: xoá snapshot cũ của job rồi ghi lại. Gọi sau khi import xong.
   */
  void reconcileAndPersist(UUID jobId);

  /**
   * Apply payment_history.csv vao snapshot da luu cua job va cap nhat status theo Buyer Paid thuc
   * te.
   */
  void applyPaymentHistory(UUID jobId, byte[] paymentContent);

  /**
   * BỔ SUNG payment_history vào snapshot đã lưu (độc lập với luồng import): CHỈ cập nhật order CÓ
   * trong file (set buyer_paid_actual + tính lại status), GIỮ NGUYÊN các order không có trong file
   * (không reset về NO_PAYMENT). Trả số order được cập nhật. Dùng cho nút bổ sung thanh toán ở
   * trang chi tiết.
   */
  int supplementPaymentHistory(UUID jobId, byte[] paymentContent);

  /**
   * Đọc snapshot kết quả đối soát đã lưu (order-level, KHÔNG kèm line) — cho trang chi tiết. Lọc
   * theo partner_name khi {@code partner} != null và trạng thái khi {@code status} != null
   * (MATCHED/MISMATCH/MISSING_PRICE).
   */
  OrderReconPageResponse storedResults(
      UUID jobId,
      int page,
      int size,
      String partner,
      String status,
      String orderId,
      LocalDate from,
      LocalDate to);

  /**
   * XEM CHÊNH LỆCH GIÁ THEO TIER (what-if, KHÔNG ghi DB): tính LẠI đối soát các đơn của 1 {@code
   * sellerId} như thể seller đó ở {@code targetTier} (0..5) thay vì tier theo lịch sử. Dùng chung
   * công thức đối soát hiện có; trả order-level kèm line lồng trong (cùng shape {@link
   * #storedResults}) để FE dựng bảng như trang chi tiết. Lọc thêm theo {@code orderId} (chứa) khi
   * != null. Ném VALIDATION_ERROR khi targetTier ngoài 0..5 hoặc thiếu sellerId.
   */
  OrderReconPageResponse previewSellerTierDiff(
      UUID jobId, String sellerId, int targetTier, String orderId, int page, int size);

  /**
   * Đọc snapshot đối soát theo TỪNG DÒNG đã lưu, cho các order ở trang (page,size) — FE ghép theo
   * (order, package, seq, sku) để hiện base/ship/tổng tự tính per-line. Lọc theo partner_name khi
   * {@code partner} != null và trạng thái khi {@code status} != null.
   */
  List<LineReconResponse> storedLineResults(
      UUID jobId,
      int page,
      int size,
      String partner,
      String status,
      String orderId,
      LocalDate from,
      LocalDate to);

  /**
   * Xuất CSV kết quả đối soát (order-level) đã lưu của 1 job. {@code mismatchOnly} = true → chỉ đơn
   * chưa khớp (status != MATCHED). Lọc theo {@code partner} khi != null và theo payment_date khi
   * {@code from}/{@code to} != null (khớp bộ lọc bảng chi tiết). Trả bytes CSV (UTF-8, có BOM cho
   * Excel).
   */
  byte[] exportResultsCsv(
      UUID jobId, String partner, boolean mismatchOnly, LocalDate from, LocalDate to);

  /**
   * Khoảng payment_date (min–max theo NGÀY) của job — để đặt tên file xuất theo ngày doanh thu. Cả
   * hai field null khi job chưa có order nào có payment_date.
   */
  PaymentDateRange paymentDateRange(UUID jobId);

  /**
   * Import file "đơn chưa khớp" đã được kế toán sửa lại số tự tính (Base/Ship/Tax/Scan tính): với
   * mỗi dòng khớp (order, package, seq, sku) — ô nào có giá trị KHÁC số đang lưu thì ghi đè + đánh
   * dấu "đã sửa tay" + ghi note; rồi TÍNH LẠI trạng thái các order bị ảnh hưởng. KHÔNG đụng bảng
   * giá.
   */
  LineCorrectionSummary importLineCorrections(UUID jobId, byte[] content);

  /**
   * Import file "Order Remake List" (cột Order ID + Old FF ID) → lưu package CŨ (Old FF ID) cần LOẠI
   * khỏi đối soát của job (cộng dồn), rồi tính lại snapshot. Trả số package remade thuộc job đã lưu.
   */
  int importRemakes(UUID jobId, byte[] content);

  /**
   * ĐỐI SOÁT LẠI PHẦN LỆCH THEO BẢNG GIÁ HIỆN TẠI (dùng khi kế toán vừa bổ sung/sửa bảng giá còn
   * thiếu). CHỈ tính lại đơn CHƯA khớp và CHƯA có dòng nào sửa tay:
   *
   * <ul>
   *   <li>đơn đã KHỚP → giữ nguyên, không tính lại (kể cả đơn đã sửa tier mà khớp);
   *   <li>đơn có dòng đã sửa tay base/ship/tax/scan → giữ nguyên số kế toán đã chốt;
   *   <li>đơn đã SỬA TIER mà còn lệch → tính lại theo giá của ĐÚNG tier đã sửa.
   * </ul>
   *
   * GIỮ {@code buyer_paid_actual} (payment) của các đơn được tính lại. Ném BusinessException khi job
   * chưa có snapshot đối soát, hoặc khi kỳ ĐÃ HOÀN THÀNH đối soát (số đã chốt — phải đưa job về chưa
   * hoàn thành trước).
   */
  RepriceSummary repriceWithCurrentPrices(UUID jobId);

  /**
   * Đọc báo cáo theo từng Seller của job, kèm note kế toán. Lọc theo payment_date khi {@code from}/
   * {@code to} != null (đơn không có payment_date bị loại khi có áp khoảng).
   */
  List<SellerSummaryResponse> storedSellerSummaries(UUID jobId, LocalDate from, LocalDate to);

  /** Lưu (upsert) ghi chú cho 1 seller trong báo cáo Seller của job. */
  void saveSellerNote(UUID jobId, String sellerId, String note);

  /** Xuất CSV báo cáo Seller của job (lọc theo payment_date như {@link #storedSellerSummaries}). */
  byte[] exportSellerSummariesCsv(UUID jobId, LocalDate from, LocalDate to);

  /** Báo cáo tổng hợp theo xưởng: số lượng và doanh thu tự tính của từng xưởng trong job. */
  List<FactorySummaryResponse> getFactorySummaries(UUID jobId, LocalDate from, LocalDate to);

  /** Báo cáo Seller theo ngày: tổng hợp chênh lệch tự tính vs thực tế theo từng (ngày, seller). */
  List<SellerDailySummaryResponse> storedSellerDailySummaries(UUID jobId, LocalDate from, LocalDate to);

  /** Xuất Excel báo cáo Seller theo ngày (cùng cấu trúc FE). */
  byte[] exportSellerDailySummariesExcel(UUID jobId, LocalDate from, LocalDate to);
}
