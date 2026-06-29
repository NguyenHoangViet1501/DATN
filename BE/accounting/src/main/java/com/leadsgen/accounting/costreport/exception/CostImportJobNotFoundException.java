package com.leadsgen.accounting.costreport.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/** Không tìm thấy job import giá vốn theo id. */
public class CostImportJobNotFoundException extends BusinessException {

  public CostImportJobNotFoundException(String message) {
    super(ErrorCode.COST_IMPORT_JOB_NOT_FOUND, message);
  }
}
