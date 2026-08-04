package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.dto.SaleReportOrderPageResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Đọc dữ liệu Sale report đã import (gom theo order) cho trang xem chi tiết. */
public interface SaleReportRecordService {

  /**
   * Gom order của 1 job (phân trang). Lọc theo partner_name khi {@code partner} != null, theo trạng
   * thái đối soát khi {@code status} != null (MATCHED/MISMATCH/MISSING_PRICE), theo {@code sellerId}
   * khi != null (chỉ đơn của 1 seller — tab xem chênh lệch giá theo tier), và theo payment_date khi
   * {@code from}/{@code to} != null ({@code to} bao trọn ngày).
   */
  SaleReportOrderPageResponse ordersForJob(
      UUID jobId,
      int page,
      int size,
      String partner,
      String status,
      String orderId,
      String sellerId,
      LocalDate from,
      LocalDate to);

  /** Tên partner (distinct) có trong 1 job — đổ vào dropdown lọc. */
  List<String> partnersForJob(UUID jobId);
}
