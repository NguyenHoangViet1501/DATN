package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostRecordPageResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Đọc dữ liệu giá vốn đã lưu của 1 job (phân trang), lọc theo order id/package/trạng thái/invoice
 * no./payment_date.
 */
public interface CostRecordService {

  CostRecordPageResponse recordsForJob(
      UUID jobId,
      int page,
      int size,
      String orderId,
      String packageId,
      String status,
      String invoiceNo,
      LocalDate from,
      LocalDate to,
      List<String> noteFilters);

  /**
   * Xuất CSV dữ liệu giá vốn (1 dòng/package, UTF-8 có BOM) theo cùng bộ lọc bảng. {@code status} =
   * MISMATCH → chỉ package lệch.
   */
  byte[] exportCsv(
      UUID jobId,
      String orderId,
      String packageId,
      String status,
      String invoiceNo,
      LocalDate from,
      LocalDate to,
      List<String> noteFilters);

  /** Danh sách invoice_no distinct của 1 job — nguồn cho dropdown lọc hóa đơn. */
  List<String> invoiceNos(UUID jobId);

  /** Lưu (upsert) ghi chú kế toán cho 1 package (job, order, package). note null/rỗng → xoá nội dung. */
  void saveNote(UUID jobId, String orderId, String packageId, String note);
}
