package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.dto.ChangePasswordRequest;
import com.leadsgen.accounting.auth.dto.LoginRequest;
import com.leadsgen.accounting.auth.dto.RegisterRequest;
import com.leadsgen.accounting.auth.dto.UserResponse;
import com.leadsgen.accounting.shared.web.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Đăng ký / đăng nhập / đổi mật khẩu. Chưa JWT — login chỉ trả thông tin user. */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

  private final AuthService authService;

  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
    return ApiResponse.ok(authService.register(request));
  }

  @PostMapping("/login")
  public ApiResponse<UserResponse> login(@Valid @RequestBody LoginRequest request) {
    return ApiResponse.ok(authService.login(request));
  }

  @PostMapping("/change-password")
  public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
    authService.changePassword(request);
    return ApiResponse.ok(null);
  }
}
