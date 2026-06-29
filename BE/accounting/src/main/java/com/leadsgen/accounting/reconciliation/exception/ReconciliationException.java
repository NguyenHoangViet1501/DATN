package com.leadsgen.accounting.reconciliation.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/** Lỗi nghiệp vụ khi import file sửa đối soát (file sai định dạng, thiếu cột...). */
public class ReconciliationException extends BusinessException {

  public ReconciliationException(String message) {
    super(ErrorCode.RECONCILIATION_CORRECTION_FAILED, message);
  }

  public ReconciliationException(String message, Throwable cause) {
    super(ErrorCode.RECONCILIATION_CORRECTION_FAILED, message, cause);
  }
}
