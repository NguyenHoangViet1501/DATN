package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.dto.CreateUserRequest;
import com.leadsgen.accounting.auth.dto.EmailAvailabilityResponse;
import com.leadsgen.accounting.auth.dto.ResetPasswordRequest;
import com.leadsgen.accounting.auth.dto.UserPageResponse;
import com.leadsgen.accounting.auth.dto.UserResponse;
import com.leadsgen.accounting.auth.security.AuthenticatedUser;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Quản lý tài khoản — màn hình "Danh sách tài khoản" của quản trị viên.
 *
 * <p>Thay cho luồng tự đăng ký đã bỏ: theo use_case_spec §3.1, tạo tài khoản là use case của Admin.
 * Toàn bộ nhóm endpoint này chỉ ADMIN gọi được, khai báo tập trung ở {@code SecurityConfig} (kể cả
 * GET — danh sách người dùng không phải thứ để kế toán viên xem).
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserAdminController {

  private final UserAdminService userAdminService;

  /** @param search tìm theo tên hiển thị hoặc email; bỏ trống = lấy tất cả. */
  @GetMapping
  public ApiResponse<UserPageResponse> list(
      @RequestParam(required = false) String search,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return ApiResponse.ok(userAdminService.list(search, page, size));
  }

  /**
   * Email đã có tài khoản chưa — form tạo tài khoản gọi khi đang gõ để báo trùng ngay, không đợi
   * bấm "Tạo tài khoản". Nằm dưới /users/** nên chỉ ADMIN gọi được (không lộ email cho người khác).
   */
  @GetMapping("/email-availability")
  public ApiResponse<EmailAvailabilityResponse> checkEmail(@RequestParam String email) {
    return ApiResponse.ok(new EmailAvailabilityResponse(userAdminService.isEmailAvailable(email)));
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
    return ApiResponse.ok(userAdminService.create(request));
  }

  /**
   * Đặt lại mật khẩu cho người khác. PUT chứ không POST: cùng một body gửi lại nhiều lần cho cùng
   * kết quả (idempotent) — đặt mật khẩu về một giá trị xác định.
   */
  @PutMapping("/{userId}/password")
  public ApiResponse<Void> resetPassword(
      @PathVariable UUID userId, @Valid @RequestBody ResetPasswordRequest request) {
    userAdminService.resetPassword(userId, request);
    return ApiResponse.ok(null);
  }

  @DeleteMapping("/{userId}")
  public ApiResponse<Void> delete(
      @PathVariable UUID userId, @AuthenticationPrincipal AuthenticatedUser currentUser) {
    userAdminService.delete(userId, currentUser.id());
    return ApiResponse.ok(null);
  }
}
