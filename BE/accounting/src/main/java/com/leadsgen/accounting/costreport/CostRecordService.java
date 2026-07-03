package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostRecordPageResponse;
import java.time.LocalDate;
import java.util.UUID;

/** Đọc dữ liệu giá vốn đã lưu của 1 job (phân trang), lọc theo order id/trạng thái/payment_date. */
public interface CostRecordService {

  CostRecordPageResponse recordsForJob(
      UUID jobId, int page, int size, String orderId, String status, LocalDate from, LocalDate to);
}
