package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.dto.WorkshopApplyResult;
import com.leadsgen.accounting.costreport.suppliercost.SupplierCostPackageRecalculator.Summary;
import com.leadsgen.accounting.costreport.suppliercost.domain.SupplierCostImportJob;
import java.time.LocalDate;
import java.util.UUID;

/** Vòng đời 1 lần đối soát giá vốn tự tính (tạo, tra cứu, áp file xưởng, cập nhật trạng thái). */
public interface SupplierCostJobService {

  /**
   * Tạo job PENDING + kích hoạt xử lý nền (giá tra theo payment_date của từng đơn).
   *
   * @param workshopContent file invoice xưởng nạp KÈM (có thể null → áp sau ở trang kết quả)
   */
  SupplierCostImportJob submit(
      byte[] content, String sourceFile, byte[] workshopContent, String workshopFile);

  SupplierCostImportJob get(UUID id);

  /**
   * Lịch sử phân trang, mới nhất trước; lọc theo ngày tạo (múi giờ VN) + tên file + trạng thái hoàn
   * thành ({@code completed} null = lấy cả hai tab).
   */
  org.springframework.data.domain.Page<SupplierCostImportJob> list(
      int page, int size, LocalDate from, LocalDate to, Boolean completed, String q);

  /** Đánh dấu ĐÃ HOÀN THÀNH / đưa lại CHƯA HOÀN THÀNH. */
  void setCompleted(UUID id, boolean completed);

  /**
   * Xoá MỀM 1 lần đối soát: ẩn khỏi danh sách, giữ dữ liệu đã tính. Đối soát ĐÃ HOÀN THÀNH → 422.
   * Idempotent: gọi lại khi đã xoá thì không đổi gì.
   */
  void softDelete(UUID id);

  /**
   * Dòng đối soát của 1 lần chạy (phân trang + hàng tổng), lọc theo {@link
   * SupplierCostRecordQuery}.
   */
  com.leadsgen.accounting.costreport.suppliercost.dto.SupplierCostRecordPageResponse records(
      SupplierCostRecordQuery query);

  /** Invoice no. có trong lần đối soát — nguồn cho dropdown lọc hoá đơn. */
  java.util.List<String> invoiceNos(UUID jobId);

  /**
   * Xuất CSV các dòng đối soát theo cùng bộ lọc của bảng (1 dòng/line-item, cột theo package chỉ
   * ghi ở dòng đầu). Không phân trang — lấy hết dòng khớp bộ lọc.
   */
  byte[] exportCsv(SupplierCostRecordQuery query);

  /**
   * Tính lại phần theo package của CẢ job + cập nhật thống kê — dùng sau khi THU HỒI một lần bổ
   * sung (số trong record đã bị sửa thẳng nên trạng thái/chênh lệch phải dựng lại).
   */
  void recomputeJob(UUID jobId);

  /**
   * Áp / bổ sung file invoice xưởng vào lần đối soát đã nạp xong.
   *
   * @param recordHistory {@code false} cho file nạp KÈM lúc import lần đầu (không phải "bổ sung")
   */
  WorkshopApplyResult applyWorkshopFile(
      UUID jobId, byte[] content, String sourceFile, boolean recordHistory);

  /** Bổ sung Sale report: chỉ thêm line-item mới, tự tính tiền rồi tính lại theo package. */
  int appendSaleReport(UUID jobId, byte[] content, String sourceFile);

  /** Lưu ghi chú kế toán cho 1 package (rỗng = xoá ghi chú). */
  void saveNote(UUID jobId, String orderId, String packageId, String note);

  /** Đổi tên hiển thị của lần đối soát (ghi vào {@code source_file}). */
  void rename(UUID id, String name);

  void markRunning(UUID id);

  void markSucceeded(UUID id, Summary summary, int rowsTotal, int rowsSkipped);

  void markFailed(UUID id, String errorMessage);
}
