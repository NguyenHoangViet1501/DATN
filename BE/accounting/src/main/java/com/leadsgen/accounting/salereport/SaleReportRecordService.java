package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.dto.SaleReportOrderPageResponse;
import java.util.List;
import java.util.UUID;

/** Đọc dữ liệu Sale report đã import (gom theo order) cho trang xem chi tiết. */
public interface SaleReportRecordService {

  /**
   * Gom order của 1 job (phân trang). Lọc theo partner_name khi {@code partner} != null và theo
   * trạng thái đối soát khi {@code status} != null (MATCHED/MISMATCH/MISSING_PRICE).
   */
  SaleReportOrderPageResponse ordersForJob(
      UUID jobId, int page, int size, String partner, String status, String orderId);

  /** Tên partner (distinct) có trong 1 job — đổ vào dropdown lọc. */
  List<String> partnersForJob(UUID jobId);
}
