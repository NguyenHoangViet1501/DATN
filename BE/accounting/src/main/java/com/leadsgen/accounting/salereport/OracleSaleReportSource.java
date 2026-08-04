package com.leadsgen.accounting.salereport;

import java.time.LocalDate;
import java.util.UUID;

/** Query Sale report trực tiếp từ Oracle read-only theo khoảng ngày đặt hàng (d_order). */
public interface OracleSaleReportSource {

  /**
   * Lấy Sale report trong khoảng [from, to] (bao trọn ngày to). {@code maxRows} &gt; 0 giới hạn số
   * dòng trả về (bảo vệ bộ nhớ); &le; 0 = không giới hạn. {@code jobId} để đăng ký statement đang
   * chạy (cho phép {@link #cancel(UUID)} hủy).
   */
  SaleReportRawData query(LocalDate from, LocalDate to, int maxRows, UUID jobId);

  /** Lấy Sale report theo danh sách Package ID từ file import. */
  SaleReportRawData queryByPackageIds(java.util.List<String> packageIds, int maxRows, UUID jobId);

  /** Hủy query đang chạy của job (best-effort): gọi Statement.cancel() → Oracle dừng query. */
  void cancel(UUID jobId);
}
