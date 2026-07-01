package com.leadsgen.accounting.reconciliation;

import com.leadsgen.accounting.reconciliation.dto.CheckDetailRow;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Báo cáo "Check detail" — danh sách đối soát theo order (lấy từ snapshot order_reconciliation),
 * cột sup gom theo tag xưởng; kèm xuất Excel (.xlsx có màu) đúng layout file kế toán.
 */
public interface CheckDetailService {

  /** Các dòng check detail của job. Lọc theo payment_date khi {@code from}/{@code to} != null. */
  List<CheckDetailRow> getCheckDetail(UUID jobId, LocalDate from, LocalDate to);

  /** Xuất .xlsx có màu (header vàng/đỏ, cột tổng) đúng layout. */
  byte[] exportXlsx(UUID jobId, LocalDate from, LocalDate to);

  /** Lưu ghi chú (note) nhập tay cho 1 order trong báo cáo Check detail của job. */
  void saveNote(UUID jobId, String orderId, String note);
}
