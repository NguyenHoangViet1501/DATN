package com.leadsgen.accounting.shared.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.web.ApiResponse;
import com.leadsgen.accounting.shared.web.ApiResponse.FieldErrorDetail;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Bắt lỗi tập trung cho toàn bộ API (§1.17): mọi lỗi trả {@link ApiResponse} với code + message,
 * KHÔNG để message trần lọt ra ngoài. BusinessException → code + status của ErrorCode; lỗi validate
 * → VALIDATION_ERROR; còn lại → INTERNAL_ERROR (log.error, không lộ chi tiết nội bộ).
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException ex) {
    ErrorCode code = ex.getErrorCode();
    log.warn("Business error {}: {}", code, ex.getMessage());
    return ResponseEntity.status(code.httpStatus())
        .body(ApiResponse.error(code.name(), ex.getMessage(), null));
  }

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
    List<FieldErrorDetail> fields =
        ex.getBindingResult().getFieldErrors().stream()
            .map(f -> new FieldErrorDetail(f.getField(), f.getDefaultMessage()))
            .toList();
    ErrorCode code = ErrorCode.VALIDATION_ERROR;
    return ResponseEntity.status(code.httpStatus())
        .body(ApiResponse.error(code.name(), code.defaultMessage(), fields));
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
    ErrorCode code = ErrorCode.INTERNAL_ERROR;
    log.error("Unhandled exception", ex);
    return ResponseEntity.status(code.httpStatus())
        .body(ApiResponse.error(code.name(), code.defaultMessage(), null));
  }
}
