package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.dto.SaleReportOrderPageResponse;
import java.util.UUID;

/** Đọc dữ liệu Sale report đã import (gom theo order) cho trang xem chi tiết. */
public interface SaleReportRecordService {

  SaleReportOrderPageResponse ordersForJob(UUID jobId, int page, int size);
}
