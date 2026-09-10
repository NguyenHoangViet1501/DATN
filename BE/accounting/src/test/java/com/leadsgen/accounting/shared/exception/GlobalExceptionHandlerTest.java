package com.leadsgen.accounting.shared.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.web.ApiResponse;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.http.MockHttpInputMessage;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Handler phải phân biệt lỗi CỦA CLIENT (4xx) với lỗi CỦA SERVER (5xx) theo §1.16/§1.17. Trước đây
 * mọi exception chuẩn của Spring MVC đều rơi vào {@code handleUnexpected} → trả 500 INTERNAL_ERROR,
 * khiến gõ sai URL hay sai UUID trông y như server sập. Test khoá lại hành vi đó.
 */
class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
  private final WebRequest request = new ServletWebRequest(new MockHttpServletRequest());

  /**
   * Body của mọi response lỗi phải là envelope ApiResponse, không phải ProblemDetail của Spring.
   */
  private static ApiResponse<?> bodyOf(ResponseEntity<?> response) {
    assertThat(response).isNotNull();
    assertThat(response.getBody()).isInstanceOf(ApiResponse.class);
    ApiResponse<?> body = (ApiResponse<?>) response.getBody();
    assertThat(body.success()).isFalse();
    return body;
  }

  @Test
  void urlKhongTonTai_tra404_khongPhai500() throws Exception {
    ResponseEntity<Object> res =
        handler.handleException(
            new NoResourceFoundException(HttpMethod.GET, "/api/products"), request);

    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(bodyOf(res).code()).isEqualTo(ErrorCode.ENDPOINT_NOT_FOUND.name());
  }

  @Test
  void pathVariableUuidSai_tra400_khongPhai500() throws Exception {
    MethodParameter param = new MethodParameter(dummyMethod(), 0);
    MethodArgumentTypeMismatchException ex =
        new MethodArgumentTypeMismatchException(
            "khong-phai-uuid",
            UUID.class,
            "jobId",
            param,
            new IllegalArgumentException("bad UUID"));

    ResponseEntity<Object> res = handler.handleException(ex, request);

    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(bodyOf(res).code()).isEqualTo(ErrorCode.VALIDATION_ERROR.name());
  }

  @Test
  void fileUploadQuaCo_tra413_khongPhai500() throws Exception {
    ResponseEntity<Object> res =
        handler.handleException(new MaxUploadSizeExceededException(25L * 1024 * 1024), request);

    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
    assertThat(bodyOf(res).code()).isEqualTo(ErrorCode.FILE_TOO_LARGE.name());
  }

  @Test
  void saiHttpMethod_tra405_giuHeaderAllow() throws Exception {
    ResponseEntity<Object> res =
        handler.handleException(
            new HttpRequestMethodNotSupportedException("DELETE", List.of("GET", "POST")), request);

    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    assertThat(bodyOf(res).code()).isEqualTo(ErrorCode.METHOD_NOT_ALLOWED.name());
    // Header do Spring tính phải được giữ nguyên khi ta đổi body.
    assertThat(res.getHeaders().getAllow())
        .containsExactlyInAnyOrder(HttpMethod.GET, HttpMethod.POST);
  }

  @Test
  void bodyJsonLoi_tra400_khongPhai500() throws Exception {
    ResponseEntity<Object> res =
        handler.handleException(
            new HttpMessageNotReadableException(
                "JSON parse error", new MockHttpInputMessage("{".getBytes())),
            request);

    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(bodyOf(res).code()).isEqualTo(ErrorCode.VALIDATION_ERROR.name());
  }

  @Test
  void validateBodyLoi_tra400_kemDanhSachFieldSai() throws Exception {
    BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Dto(null), "dto");
    binding.rejectValue("name", "NotBlank", "không được để trống");
    MethodArgumentNotValidException ex =
        new MethodArgumentNotValidException(new MethodParameter(dummyMethod(), 0), binding);

    ResponseEntity<Object> res = handler.handleException(ex, request);

    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    ApiResponse<?> body = bodyOf(res);
    assertThat(body.code()).isEqualTo(ErrorCode.VALIDATION_ERROR.name());
    assertThat(body.errors())
        .singleElement()
        .satisfies(
            f -> {
              assertThat(f.field()).isEqualTo("name");
              assertThat(f.message()).isEqualTo("không được để trống");
            });
  }

  /**
   * {@code @PreAuthorize} ném AccessDeniedException từ BÊN TRONG controller nên advice bắt được
   * trước AccessDeniedHandler của Spring Security. Không xử lý riêng thì lỗi phân quyền bình
   * thường lại trả 500.
   */
  @Test
  void thieuQuyen_tra403_khongPhai500() {
    ResponseEntity<ApiResponse<Void>> res =
        handler.handleAccessDenied(new AccessDeniedException("Access Denied"));

    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(bodyOf(res).code()).isEqualTo(ErrorCode.FORBIDDEN.name());
  }

  @Test
  void businessException_giuStatusCuaErrorCode() {
    ResponseEntity<ApiResponse<Void>> res =
        handler.handleBusiness(
            new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy job"));

    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(bodyOf(res).code()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND.name());
  }

  /** Lỗi thật sự không lường trước vẫn phải là 500 — đây mới là trường hợp INTERNAL_ERROR. */
  @Test
  void loiKhongLuongTruoc_van500() {
    ResponseEntity<ApiResponse<Void>> res =
        handler.handleUnexpected(new IllegalStateException("DB connection pool exhausted"));

    assertThat(res.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    ApiResponse<?> body = bodyOf(res);
    assertThat(body.code()).isEqualTo(ErrorCode.INTERNAL_ERROR.name());
    // Không lộ chi tiết nội bộ ra response (§1.17).
    assertThat(body.message()).isEqualTo(ErrorCode.INTERNAL_ERROR.defaultMessage());
    assertThat(body.message()).doesNotContain("pool exhausted");
  }

  // --- fixture ---

  private record Dto(String name) {}

  @SuppressWarnings("unused")
  private void target(Dto dto) {
    // Chỉ để lấy MethodParameter cho các exception cần nó.
  }

  private static java.lang.reflect.Method dummyMethod() throws NoSuchMethodException {
    return GlobalExceptionHandlerTest.class.getDeclaredMethod("target", Dto.class);
  }
}
