package com.leadsgen.accounting.shared.exception;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.web.ApiResponse;
import com.leadsgen.accounting.shared.web.ApiResponse.FieldErrorDetail;
import java.util.List;
import org.apache.catalina.connector.ClientAbortException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.util.WebUtils;

/**
 * Bắt lỗi tập trung cho toàn bộ API (§1.17): mọi lỗi trả {@link ApiResponse} với code + message,
 * KHÔNG để message trần lọt ra ngoài.
 *
 * <p>Phân tầng theo §1.17 — BusinessException (4xx, lường trước) vs lỗi không lường trước (5xx):
 *
 * <ul>
 *   <li>{@link BusinessException} → code + status của {@link ErrorCode}.
 *   <li>Request sai (URL không tồn tại, sai method, UUID không parse được, body JSON lỗi, file
 *       upload quá cỡ...) → 4xx theo §1.16. Đây là lỗi CỦA CLIENT, tuyệt đối không trả 500: kế thừa
 *       {@link ResponseEntityExceptionHandler} để lấy sẵn 20 exception chuẩn của Spring MVC kèm
 *       status đúng, rồi {@link #handleExceptionInternal} đổi body ProblemDetail của Spring sang
 *       envelope {@link ApiResponse}. Cách này không bỏ sót khi Spring thêm exception mới, khác với
 *       việc tự liệt kê từng {@code @ExceptionHandler}.
 *   <li>Còn lại → INTERNAL_ERROR 500 (log.error, không lộ chi tiết nội bộ ra response).
 * </ul>
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<ApiResponse<Void>> handleBusiness(BusinessException ex) {
    ErrorCode code = ex.getErrorCode();
    log.warn("Business error {}: {}", code, ex.getMessage());
    return ResponseEntity.status(code.httpStatus())
        .body(ApiResponse.error(code.name(), ex.getMessage(), null));
  }

  /**
   * Lỗi validate body {@code @Valid} — trả kèm danh sách field sai để FE hiển thị đúng ô nhập.
   * Override của lớp cha thay cho {@code @ExceptionHandler} riêng: khai báo trùng type mà lớp cha
   * đã nhận sẽ làm Spring báo "Ambiguous @ExceptionHandler" lúc khởi động.
   */
  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    List<FieldErrorDetail> fields =
        ex.getBindingResult().getFieldErrors().stream()
            .map(f -> new FieldErrorDetail(f.getField(), f.getDefaultMessage()))
            .toList();
    ErrorCode code = ErrorCode.VALIDATION_ERROR;
    log.warn("Validation error: {} field sai", fields.size());
    return new ResponseEntity<>(
        ApiResponse.error(code.name(), code.defaultMessage(), fields), headers, status);
  }

  /**
   * Điểm đổi body duy nhất cho MỌI exception lớp cha xử lý: giữ nguyên status + header mà Spring đã
   * tính (ví dụ {@code Allow} của 405, {@code Accept} của 415), chỉ thay ProblemDetail bằng {@link
   * ApiResponse}.
   */
  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception ex, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    // Lớp cha trả null khi response không còn ghi được nữa (client đã ngắt kết nối).
    if (status.equals(HttpStatus.INTERNAL_SERVER_ERROR)) {
      request.setAttribute(WebUtils.ERROR_EXCEPTION_ATTRIBUTE, ex, RequestAttributes.SCOPE_REQUEST);
    }

    ErrorCode code = errorCodeFor(status);
    if (status.is5xxServerError()) {
      log.error("Lỗi phía server: {}", ex.getMessage(), ex);
    } else if (code == ErrorCode.ENDPOINT_NOT_FOUND) {
      // 404 đường dẫn lạ là "rác" thường trực (bot/scanner quét trên server public) → DEBUG,
      // để mức WARN sẽ làm loãng log thật (§1.18).
      log.debug("Không có endpoint: {}", ex.getMessage());
    } else {
      log.warn("Request không hợp lệ ({}): {}", code, ex.getMessage());
    }

    return new ResponseEntity<>(
        ApiResponse.error(code.name(), code.defaultMessage(), null), headers, status);
  }

  /** Map status Spring đã xác định → ErrorCode có cùng status, để code trong body không lệch. */
  private static ErrorCode errorCodeFor(HttpStatusCode status) {
    if (status.equals(HttpStatus.NOT_FOUND)) {
      return ErrorCode.ENDPOINT_NOT_FOUND;
    }
    if (status.equals(HttpStatus.METHOD_NOT_ALLOWED)) {
      return ErrorCode.METHOD_NOT_ALLOWED;
    }
    if (status.equals(HttpStatus.NOT_ACCEPTABLE)) {
      return ErrorCode.NOT_ACCEPTABLE;
    }
    if (status.equals(HttpStatus.UNSUPPORTED_MEDIA_TYPE)) {
      return ErrorCode.UNSUPPORTED_MEDIA_TYPE;
    }
    if (status.equals(HttpStatus.PAYLOAD_TOO_LARGE)) {
      return ErrorCode.FILE_TOO_LARGE;
    }
    if (status.equals(HttpStatus.SERVICE_UNAVAILABLE)) {
      return ErrorCode.SERVICE_UNAVAILABLE;
    }
    // 400 và các 4xx còn lại: thiếu param, JSON không parse được, kiểu dữ liệu sai...
    if (status.is4xxClientError()) {
      return ErrorCode.VALIDATION_ERROR;
    }
    return ErrorCode.INTERNAL_ERROR;
  }

  /**
   * Thiếu quyền ở tầng method ({@code @PreAuthorize}). Exception này ném BÊN TRONG controller nên
   * advice bắt được TRƯỚC {@code AccessDeniedHandler} của Spring Security — không xử lý riêng ở
   * đây thì nó rơi vào {@link #handleUnexpected} và trả 500 cho một lỗi phân quyền bình thường.
   *
   * <p>({@code AccessDeniedHandler} vẫn cần cho các trường hợp bị chặn ngay ở filter chain, tức
   * chưa vào tới controller.)
   */
  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
    ErrorCode code = ErrorCode.FORBIDDEN;
    log.warn("Thiếu quyền: {}", ex.getMessage());
    return ResponseEntity.status(code.httpStatus())
        .body(ApiResponse.error(code.name(), code.defaultMessage(), null));
  }

  /** Tương tự cho lỗi xác thực ném từ trong controller/service. */
  @ExceptionHandler(AuthenticationException.class)
  public ResponseEntity<ApiResponse<Void>> handleAuthentication(AuthenticationException ex) {
    ErrorCode code = ErrorCode.UNAUTHORIZED;
    log.warn("Chưa xác thực: {}", ex.getMessage());
    return ResponseEntity.status(code.httpStatus())
        .body(ApiResponse.error(code.name(), code.defaultMessage(), null));
  }

  /**
   * Client đóng kết nối giữa chừng (reload/chuyển trang/timeout phía FE) → server không thể ghi nốt
   * response. Lành tính, KHÔNG phải lỗi nội bộ: chỉ log DEBUG và KHÔNG trả body (socket đã đóng).
   *
   * <p>Chỉ còn {@code ClientAbortException} của Tomcat ở đây; {@code
   * AsyncRequestNotUsableException} đã do lớp cha xử lý (trả null body, cùng ý nghĩa).
   */
  @ExceptionHandler(ClientAbortException.class)
  public void handleClientAbort(ClientAbortException ex) {
    log.debug("Client aborted connection: {}", ex.getMessage());
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
    ErrorCode code = ErrorCode.INTERNAL_ERROR;
    log.error("Unhandled exception", ex);
    return ResponseEntity.status(code.httpStatus())
        .body(ApiResponse.error(code.name(), code.defaultMessage(), null));
  }
}
