package com.leadsgen.accounting.product.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/** Lỗi khi query data master từ Oracle (mất kết nối, timeout, SQL lỗi...). */
public class OracleQueryException extends BusinessException {

  public OracleQueryException(String message, Throwable cause) {
    super(ErrorCode.ORACLE_QUERY_FAILED, message, cause);
  }
}
