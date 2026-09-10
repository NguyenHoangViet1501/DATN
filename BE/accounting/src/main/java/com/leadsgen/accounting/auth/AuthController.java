package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.dto.ChangePasswordRequest;
import com.leadsgen.accounting.auth.dto.LoginRequest;
import com.leadsgen.accounting.auth.dto.RefreshTokenRequest;
import com.leadsgen.accounting.auth.dto.TokenResponse;
import com.leadsgen.accounting.auth.dto.UserResponse;
import com.leadsgen.accounting.auth.security.AuthenticatedUser;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Phân hệ Xác thực & Tài khoản (use_case_spec §2.1).
 *
 * <p>Luật truy cập khai báo tập trung ở {@code SecurityConfig}: {@code /login}, {@code /refresh} và
 * {@code /logout} là public; các endpoint còn lại cần đăng nhập.
 *
 * <p>KHÔNG có endpoint tự đăng ký: tài khoản do quản trị viên tạo qua
 * {@code POST /api/v1/users} ({@link UserAdminController}).
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

  private final AuthService authService;

  @PostMapping("/login")
  public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
    return ApiResponse.ok(authService.login(request));
  }

  /**
   * Cấp lại cặp token. Là endpoint public vì access token lúc này đã hết hạn — danh tính được
   * chứng minh bằng chính refresh token trong body.
   */
  @PostMapping("/refresh")
  public ApiResponse<TokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
    return ApiResponse.ok(authService.refresh(request.refreshToken()));
  }

  @PostMapping("/logout")
  public ApiResponse<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
    authService.logout(request.refreshToken());
    return ApiResponse.ok(null);
  }

  @PostMapping("/change-password")
  public ApiResponse<Void> changePassword(
      @AuthenticationPrincipal AuthenticatedUser currentUser,
      @Valid @RequestBody ChangePasswordRequest request) {
    authService.changePassword(currentUser.id(), request);
    return ApiResponse.ok(null);
  }

  /** Xem thông tin cá nhân. Đọc lại từ DB chứ không trả claim trong token, để phản ánh quyền mới nhất. */
  @GetMapping("/me")
  public ApiResponse<UserResponse> me(@AuthenticationPrincipal AuthenticatedUser currentUser) {
    return ApiResponse.ok(authService.currentUser(currentUser.id()));
  }
}
