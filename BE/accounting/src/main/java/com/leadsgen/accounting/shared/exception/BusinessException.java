package com.leadsgen.accounting.shared.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;

/**
 * Lỗi nghiệp vụ (4xx, expected) — LUÔN mang {@link ErrorCode} (§1.17). KHÔNG ném message trần;
 * GlobalExceptionHandler map ra ApiResponse với code + http status từ ErrorCode.
 */
public class BusinessException extends RuntimeException {

  private final ErrorCode errorCode;

  public BusinessException(ErrorCode errorCode) {
    super(errorCode.defaultMessage());
    this.errorCode = errorCode;
  }

  public BusinessException(ErrorCode errorCode, String message) {
    super(message);
    this.errorCode = errorCode;
  }

  public BusinessException(ErrorCode errorCode, String message, Throwable cause) {
    super(message, cause);
    this.errorCode = errorCode;
  }

  public ErrorCode getErrorCode() {
    return errorCode;
  }
}
