package com.leadsgen.accounting.shared.web;

import java.time.Instant;
import java.util.List;

/**
 * Envelope chung cho mọi response API (§1.16). Thành công: {@code success=true, code=SUCCESS,
 * data=...}. Lỗi: {@code success=false, code=<ErrorCode>, message, errors[]}. JSON key → snake_case
 * (cấu hình Jackson toàn cục).
 *
 * @param <T> kiểu data khi thành công
 */
public record ApiResponse<T>(
    boolean success,
    String code,
    String message,
    T data,
    List<FieldErrorDetail> errors,
    String traceId,
    Instant timestamp) {

  /** Chi tiết lỗi theo field (validation). */
  public record FieldErrorDetail(String field, String message) {}

  public static <T> ApiResponse<T> ok(T data) {
    return new ApiResponse<>(
        true, "SUCCESS", "Thành công", data, null, currentTraceId(), Instant.now());
  }

  public static <T> ApiResponse<T> error(
      String code, String message, List<FieldErrorDetail> errors) {
    return new ApiResponse<>(false, code, message, null, errors, currentTraceId(), Instant.now());
  }

  private static String currentTraceId() {
    return org.slf4j.MDC.get("trace_id");
  }
}
