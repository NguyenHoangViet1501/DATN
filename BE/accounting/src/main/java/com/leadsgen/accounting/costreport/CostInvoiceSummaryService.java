package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostInvoiceSummaryResponse;
import java.util.List;
import java.util.UUID;

/** Tab "Tổng hợp invoice" của 1 kỳ: mỗi số hoá đơn là 1 thẻ tổng tiền theo xưởng. */
public interface CostInvoiceSummaryService {

  /**
   * Các thẻ tổng hợp của kỳ, sắp theo số hoá đơn tăng dần; nhóm CHƯA có số hoá đơn xếp cuối. Kỳ
   * chưa có dòng nào → danh sách rỗng.
   */
  List<CostInvoiceSummaryResponse> invoiceSummaries(UUID jobId);
}
