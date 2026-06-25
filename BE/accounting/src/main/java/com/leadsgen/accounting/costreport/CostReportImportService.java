package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import java.util.UUID;

/** Import file giá vốn: parse + upsert dòng cost_records cho 1 job. */
public interface CostReportImportService {

  CostImportSummary importCostReport(byte[] content, String sourceFile, UUID jobId);

  /**
   * Bổ sung dữ liệu XƯỞNG (file template) vào snapshot đã có của job: khớp theo PackageID → cập nhật
   * base_cost/shipping_fee/total_amount/partner/invoice_no + tính chênh lệch base/ship. Trả số dòng
   * được cập nhật.
   */
  int applyWorkshopCosts(UUID jobId, byte[] workshopContent);
}
