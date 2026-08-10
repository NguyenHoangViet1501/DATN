package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import java.util.UUID;

/**
 * Import file giá vốn: parse + upsert dòng cost_records cho 1 job.
 *
 * <p>Mỗi loại file có 2 cửa ngõ: bản cho LẦN ĐẦU của kỳ (không ghi lịch sử) và bản BỔ SUNG (ghi
 * lịch sử để xem lại + thu hồi được). Tách thành 2 method thay vì 1 cờ boolean để nơi gọi đọc là
 * biết ngay đang ở luồng nào.
 */
public interface CostReportImportService {

  /** Import file report LẦN ĐẦU của kỳ — không ghi lịch sử bổ sung. */
  CostImportSummary importCostReport(byte[] content, String sourceFile, UUID jobId);

  /**
   * Như trên nhưng CHỈ giữ dòng có ngày duyệt đơn ({@code D_ACCEPTED}) trong {@code month} — luồng
   * import invoice theo tháng. {@code month} null → không lọc (giống bản không tham số).
   *
   * @throws com.leadsgen.accounting.costreport.exception.CostReportImportException nếu file không
   *     còn dòng nào sau khi lọc (chọn sai tháng / sai file)
   */
  CostImportSummary importCostReport(
      byte[] content, String sourceFile, UUID jobId, java.time.YearMonth month);

  /**
   * BỔ SUNG thêm file report vào kỳ đã có: upsert theo khoá nghiệp vụ, đồng thời ghi lịch sử những
   * dòng ĐỔI GIÁ / mới thêm.
   */
  CostImportSummary appendCostReport(byte[] content, String sourceFile, UUID jobId);

  /** Bản BỔ SUNG có lọc theo tháng — dùng khi bổ sung report vào kỳ invoice theo tháng. */
  CostImportSummary appendCostReport(
      byte[] content, String sourceFile, UUID jobId, java.time.YearMonth month);

  /**
   * Áp dữ liệu XƯỞNG (file template) LẦN ĐẦU (nộp cùng lúc tạo kỳ): khớp theo PackageID → cập nhật
   * base/ship/label/tax/total + partner + invoice_no, rồi tính lại chênh lệch. Không ghi lịch sử.
   */
  WorkshopApplyResult applyWorkshopCosts(UUID jobId, byte[] workshopContent, String sourceFile);

  /** Như trên nhưng là lần BỔ SUNG: ghi lịch sử những package đổi giá / mới thêm. */
  WorkshopApplyResult supplementWorkshopCosts(
      UUID jobId, byte[] workshopContent, String sourceFile);

  /**
   * Tính lại tổng CMS / chênh lệch / trạng thái cho toàn bộ dòng của 1 kỳ. Dùng sau khi THU HỒI một
   * lần bổ sung (giá đã bị sửa thẳng vào record nên phải đối soát lại).
   */
  void recomputeJob(UUID jobId);
}
