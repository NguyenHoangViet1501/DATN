package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostRecordPageResponse;
import java.util.UUID;

/** Đọc dữ liệu giá vốn đã lưu của 1 job (phân trang). */
public interface CostRecordService {

  CostRecordPageResponse recordsForJob(UUID jobId, int page, int size, String orderId);
}
