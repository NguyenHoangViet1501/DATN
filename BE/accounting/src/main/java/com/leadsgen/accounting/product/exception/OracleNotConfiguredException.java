package com.leadsgen.accounting.product.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/** Gọi tính năng query Oracle khi chưa bật/cấu hình kết nối (oracle.enabled=false). */
public class OracleNotConfiguredException extends BusinessException {

  public OracleNotConfiguredException() {
    super(ErrorCode.ORACLE_NOT_CONFIGURED);
  }
}
