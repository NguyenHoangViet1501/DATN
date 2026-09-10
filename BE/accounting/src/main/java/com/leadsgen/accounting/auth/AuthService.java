package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.dto.ChangePasswordRequest;
import com.leadsgen.accounting.auth.dto.LoginRequest;
import com.leadsgen.accounting.auth.dto.TokenResponse;
import com.leadsgen.accounting.auth.dto.UserResponse;
import java.util.UUID;

/**
 * Đăng nhập / cấp lại token / đăng xuất / đổi mật khẩu (JWT + refresh token).
 *
 * <p>Tạo tài khoản KHÔNG nằm ở đây — đó là việc của quản trị viên, xem {@code UserAdminService}.
 */
public interface AuthService {

  TokenResponse login(LoginRequest request);

  /** Đổi refresh token còn hiệu lực lấy cặp token mới; token cũ bị thu hồi ngay (rotation). */
  TokenResponse refresh(String refreshToken);

  /** Thu hồi refresh token của phiên hiện tại. Token hỏng/đã thu hồi coi như đã đăng xuất. */
  void logout(String refreshToken);

  /** Đổi mật khẩu của chính người đang đăng nhập; mọi phiên khác bị đăng xuất. */
  void changePassword(UUID userId, ChangePasswordRequest request);

  UserResponse currentUser(UUID userId);
}
