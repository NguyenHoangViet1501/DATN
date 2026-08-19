package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.reconciliation.dto.ImportReconcileResponse;
import com.leadsgen.accounting.salereport.domain.SaleReportImportJob;
import com.leadsgen.accounting.salereport.dto.SaleReportImportJobPageResponse;
import com.leadsgen.accounting.salereport.dto.SaleReportImportSummary;
import com.leadsgen.accounting.salereport.dto.SaleReportImportJobResponse;
import java.time.LocalDate;
import java.util.UUID;

/** Vòng đời job import Sale report (submit + poll trạng thái). */
public interface SaleReportImportJobService {

  SaleReportImportJob submit(byte[] content, String sourceFile);

  SaleReportImportJob submit(byte[] content, String sourceFile, byte[] paymentContent);

  /**
   * Import ĐỒNG BỘ (ngay trong request) rồi đối soát luôn — dùng để test/đối soát nhanh file nhỏ.
   * Khác {@link #submit} (async): trả kết quả đối soát ngay, không cần poll.
   */
  ImportReconcileResponse importAndReconcile(byte[] content, String sourceFile, int page, int size);

  SaleReportImportJob get(UUID id);

  /** Lấy thông tin job kèm theo statusCounts (đếm số đơn theo từng trạng thái đối soát). */
  SaleReportImportJobResponse getJobResponse(UUID id);

  /**
   * Lịch sử import theo trang, lọc theo khoảng ngày + tab hoàn thành.
   *
   * @param name tìm theo TÊN report (khớp một phần, không phân biệt hoa/thường); null/rỗng → không
   *     lọc theo tên
   */
  SaleReportImportJobPageResponse listJobs(
      int page, int size, LocalDate from, LocalDate to, boolean completed, String name);

  /** Đánh dấu job đã/chưa hoàn thành đối soát (chuyển tab). */
  void setCompleted(UUID id, boolean completed);

  /** Đổi TÊN hiển thị của lần đối soát (mặc định lấy theo tên file import). */
  void rename(UUID id, String name);

  /**
   * Xoá MỀM 1 lần đối soát → ẩn khỏi danh sách, dữ liệu đã import vẫn giữ. Idempotent (xoá lại không
   * lỗi).
   *
   * @throws com.leadsgen.accounting.shared.exception.BusinessException nếu đối soát ĐÃ HOÀN THÀNH
   *     (phải "Đưa lại" tab chưa hoàn thành trước khi xoá)
   */
  void softDelete(UUID id);

  void markRunning(UUID id);

  void markSucceeded(UUID id, SaleReportImportSummary summary);

  void markFailed(UUID id, String errorMessage);
}
