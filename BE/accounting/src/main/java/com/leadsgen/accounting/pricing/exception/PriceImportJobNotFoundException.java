package com.leadsgen.accounting.pricing.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/** Không tìm thấy job import theo id — code PRICE_IMPORT_JOB_NOT_FOUND (404). */
public class PriceImportJobNotFoundException extends BusinessException {

  public PriceImportJobNotFoundException(String message) {
    super(ErrorCode.PRICE_IMPORT_JOB_NOT_FOUND, message);
  }
}
