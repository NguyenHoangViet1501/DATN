package com.leadsgen.accounting.salereport;

import com.leadsgen.accounting.salereport.dto.SaleReportImportSummary;
import java.util.UUID;

/** Nạp file Sale report (CSV) vào sale_report_records — upsert idempotent theo khóa line-item. */
public interface SaleReportImportService {

  SaleReportImportSummary importSaleReport(byte[] content, String sourceFile, UUID jobId);
}
