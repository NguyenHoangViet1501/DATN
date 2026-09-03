package com.leadsgen.accounting.costreport.suppliercost;

import com.leadsgen.accounting.costreport.dto.CostInvoiceSummaryResponse;
import java.util.List;
import java.util.UUID;

/**
 * Tab "Tổng hợp invoice" của 1 lần đối soát giá vốn TỰ TÍNH: mỗi số hoá đơn là 1 thẻ tổng tiền theo
 * xưởng — cùng nội dung và cùng cách tính với tab của luồng Import report.
 */
public interface SupplierCostInvoiceSummaryService {

  /**
   * Các thẻ tổng hợp của lần đối soát, sắp theo số hoá đơn tăng dần; nhóm CHƯA có số hoá đơn xếp
   * cuối. Chưa áp file xưởng → mọi package rơi vào nhóm chưa có hoá đơn với số tiền 0.
   */
  List<CostInvoiceSummaryResponse> invoiceSummaries(UUID jobId);
}
