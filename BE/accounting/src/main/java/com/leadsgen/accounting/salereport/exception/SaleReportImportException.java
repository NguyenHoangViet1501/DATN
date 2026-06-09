package com.leadsgen.accounting.salereport.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/** Lỗi nghiệp vụ khi import Sale report (file sai định dạng, thiếu cột...). */
public class SaleReportImportException extends BusinessException {

  public SaleReportImportException(String message) {
    super(ErrorCode.SALE_REPORT_IMPORT_FAILED, message);
  }

  public SaleReportImportException(String message, Throwable cause) {
    super(ErrorCode.SALE_REPORT_IMPORT_FAILED, message, cause);
  }
}
