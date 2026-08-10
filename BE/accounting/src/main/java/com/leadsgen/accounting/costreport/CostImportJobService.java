package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.domain.CostImportJob;
import com.leadsgen.accounting.costreport.domain.CostImportJobKind;
import com.leadsgen.accounting.costreport.dto.CostImportJobPageResponse;
import com.leadsgen.accounting.costreport.dto.CostImportJobResponse;
import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/** Vòng đời job import giá vốn (submit + poll trạng thái). */
public interface CostImportJobService {

  CostImportJob submit(byte[] content, String sourceFile);

  /**
   * Import report + kèm file xưởng (template) áp luôn sau import. {@code workshopContent} có thể
   * null.
   */
  CostImportJob submit(
      byte[] content, String sourceFile, byte[] workshopContent, String workshopSourceFile);

  /**
   * Import INVOICE THEO THÁNG: cùng file report như đối soát giá vốn, nhưng job được đánh dấu
   * {@code kind = MONTHLY_INVOICE} và chỉ giữ dòng có ngày duyệt đơn (D_ACCEPTED) trong {@code
   * month}.
   */
  CostImportJob submitMonthlyInvoice(byte[] content, String sourceFile, YearMonth month);

  CostImportJob get(UUID id);

  /** Lấy thông tin job kèm theo statusCounts (đếm số package theo từng trạng thái đối soát). */
  CostImportJobResponse getJobResponse(UUID id);

  /**
   * Lịch sử import theo trang, lọc theo khoảng ngày + tab hoàn thành.
   *
   * @param name tìm theo TÊN report (khớp một phần, không phân biệt hoa/thường); null/rỗng → không
   *     lọc theo tên
   * @param completed null → lấy CẢ hai (tab invoice theo tháng không tách đã/chưa hoàn thành)
   * @param kind chỉ trả job của ĐÚNG loại này — 2 tab đối soát giá vốn và tab invoice theo tháng
   *     dùng chung bảng nên bắt buộc lọc, nếu không job của tab này sẽ hiện ở tab kia
   */
  CostImportJobPageResponse listJobs(
      int page,
      int size,
      LocalDate from,
      LocalDate to,
      Boolean completed,
      String name,
      CostImportJobKind kind);

  /** Đánh dấu đối soát đã hoàn thành (true) hoặc đưa lại chưa hoàn thành (false). */
  void setCompleted(UUID id, boolean completed);

  /**
   * Xoá MỀM 1 lần đối soát → ẩn khỏi danh sách, dữ liệu đã import vẫn giữ. Idempotent (xoá lại
   * không lỗi).
   *
   * @throws com.leadsgen.accounting.shared.exception.BusinessException nếu đối soát ĐÃ HOÀN THÀNH
   *     (phải "Đưa lại" tab chưa hoàn thành trước khi xoá)
   */
  void softDelete(UUID id);

  void markRunning(UUID id);

  /** Lưu kết quả áp file xưởng (import kèm cùng lúc) để dialog hiển thị số khớp/không khớp. */
  void recordWorkshopResult(UUID id, WorkshopApplyResult result);

  void markSucceeded(UUID id, CostImportSummary summary);

  void markFailed(UUID id, String errorMessage);

  /** Cộng dồn số dòng khi BỔ SUNG report vào job đã có (append). */
  void addImportedRows(UUID id, CostImportSummary summary);

  /** Đổi TÊN hiển thị của job (mặc định là tên file import). Ném lỗi nếu job không tồn tại. */
  void rename(UUID id, String name);

  /** Ghi mốc lần cuối bấm "Fill hoá đơn" (kỳ invoice theo tháng) để FE hiện thời điểm đã fill. */
  void markInvoiceFilled(UUID id);
}
