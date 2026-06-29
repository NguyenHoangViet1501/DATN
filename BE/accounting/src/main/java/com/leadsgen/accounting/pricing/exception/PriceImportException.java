package com.leadsgen.accounting.pricing.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;

/**
 * Lỗi nghiệp vụ khi import file giá bán (file sai định dạng, thiếu cột...) — code
 * PRICE_IMPORT_FAILED.
 */
public class PriceImportException extends BusinessException {

  public PriceImportException(String message) {
    super(ErrorCode.PRICE_IMPORT_FAILED, message);
  }

  public PriceImportException(String message, Throwable cause) {
    super(ErrorCode.PRICE_IMPORT_FAILED, message, cause);
  }
}
