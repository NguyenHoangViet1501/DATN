package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostRecordPageResponse;
import java.time.LocalDate;
import java.util.UUID;

/** Đọc dữ liệu giá vốn đã lưu của 1 job (phân trang), lọc theo order id/trạng thái/payment_date. */
public interface CostRecordService {

  CostRecordPageResponse recordsForJob(
      UUID jobId,
      int page,
      int size,
      String orderId,
      String packageId,
      String status,
      LocalDate from,
      LocalDate to);

  /**
   * Xuất CSV dữ liệu giá vốn (1 dòng/package, UTF-8 có BOM) theo cùng bộ lọc bảng. {@code status} =
   * MISMATCH → chỉ package lệch.
   */
  byte[] exportCsv(
      UUID jobId, String orderId, String packageId, String status, LocalDate from, LocalDate to);

  /** Lưu (upsert) ghi chú kế toán cho 1 package (job, order, package). note null/rỗng → xoá nội dung. */
  void saveNote(UUID jobId, String orderId, String packageId, String note);
}
