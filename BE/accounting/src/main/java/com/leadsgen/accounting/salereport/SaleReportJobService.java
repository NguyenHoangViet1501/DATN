package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.domain.SaleReportJob;
import java.time.LocalDate;
import java.util.UUID;

/** Vòng đời job lấy Sale report từ Oracle (async): tạo → chạy nền → lấy kết quả/CSV. */
public interface SaleReportJobService {

  /** Tạo job PENDING (commit ngay) + phát event cho worker nền. */
  SaleReportJob submit(LocalDate from, LocalDate to);

  /** Tạo job PENDING cho danh sách Package ID + phát event cho worker nền. */
  SaleReportJob submitPackageJob(java.util.List<String> packageIds);

  /** Lấy job (404 nếu không tồn tại). */
  SaleReportJob get(UUID id);

  /** PENDING → RUNNING. Trả false nếu job không còn ở PENDING (vd đã bị hủy) → worker bỏ chạy. */
  boolean markRunning(UUID id);

  /** Lưu kết quả + đếm dòng/cột → SUCCEEDED (chỉ khi đang RUNNING). */
  void markSucceeded(UUID id, SaleReportRawData data, boolean truncated);

  void markFailed(UUID id, String errorMessage);

  /** Đánh dấu job CANCELLED (chỉ khi PENDING/RUNNING). Trả job sau cập nhật. */
  SaleReportJob cancel(UUID id);

  /** Kết quả đã lưu (headers + rows) để hiển thị. Job chưa SUCCEEDED → lỗi. */
  SaleReportRawData result(UUID id);

  /** Kết quả đã lưu → CSV (UTF-8 có BOM). */
  byte[] exportCsv(UUID id);
}
