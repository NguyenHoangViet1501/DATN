package com.leadsgen.accounting.salereport.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/** Không tìm thấy job import Sale report theo id. */
public class SaleReportImportJobNotFoundException extends BusinessException {

  public SaleReportImportJobNotFoundException(String message) {
    super(ErrorCode.SALE_REPORT_IMPORT_JOB_NOT_FOUND, message);
  }
}
