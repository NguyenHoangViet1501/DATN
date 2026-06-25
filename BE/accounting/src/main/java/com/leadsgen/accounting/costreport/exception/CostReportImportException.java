package com.leadsgen.accounting.costreport.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/** Lỗi nghiệp vụ khi import file giá vốn (file sai định dạng, thiếu cột...). */
public class CostReportImportException extends BusinessException {

  public CostReportImportException(String message) {
    super(ErrorCode.COST_REPORT_IMPORT_FAILED, message);
  }

  public CostReportImportException(String message, Throwable cause) {
    super(ErrorCode.COST_REPORT_IMPORT_FAILED, message, cause);
  }
}
