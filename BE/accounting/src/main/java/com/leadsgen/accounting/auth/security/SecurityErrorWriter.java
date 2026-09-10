package com.leadsgen.accounting.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * 401/403 do Spring Security chặn xảy ra TRƯỚC khi request tới controller, nên
 * {@code GlobalExceptionHandler} không bắt được — mặc định Spring trả trang lỗi HTML của servlet
 * container. Lớp này ghi thẳng envelope {@link ApiResponse} để FE chỉ phải xử lý một dạng body duy
 * nhất cho mọi lỗi.
 *
 * <p>Gộp cả hai handler vào một lớp vì chúng chỉ khác nhau ở mã lỗi.
 */
@Component
@RequiredArgsConstructor
public class SecurityErrorWriter implements AuthenticationEntryPoint, AccessDeniedHandler {

  private static final Logger log = LoggerFactory.getLogger(SecurityErrorWriter.class);

  private final ObjectMapper objectMapper;

  /** Chưa đăng nhập / token hỏng / token hết hạn → 401. */
  @Override
  public void commence(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
      throws IOException {
    log.debug("Từ chối truy cập (chưa xác thực) {} {}", request.getMethod(), request.getRequestURI());
    write(response, ErrorCode.UNAUTHORIZED);
  }

  /** Đã đăng nhập nhưng thiếu quyền → 403. Log WARN vì đây là tín hiệu đáng chú ý. */
  @Override
  public void handle(
      HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
      throws IOException {
    log.warn("Từ chối truy cập (thiếu quyền) {} {}", request.getMethod(), request.getRequestURI());
    write(response, ErrorCode.FORBIDDEN);
  }

  private void write(HttpServletResponse response, ErrorCode code) throws IOException {
    response.setStatus(code.httpStatus().value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    objectMapper.writeValue(
        response.getOutputStream(), ApiResponse.error(code.name(), code.defaultMessage(), null));
  }
}
