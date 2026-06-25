package com.leadsgen.accounting.costreport;

import com.leadsgen.accounting.costreport.dto.CostImportSummary;
import java.util.UUID;

/** Import file giá vốn: parse + upsert dòng cost_records cho 1 job. */
public interface CostReportImportService {

  CostImportSummary importCostReport(byte[] content, String sourceFile, UUID jobId);
}
