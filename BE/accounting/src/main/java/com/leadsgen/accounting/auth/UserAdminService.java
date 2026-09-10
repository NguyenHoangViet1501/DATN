package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.dto.CreateUserRequest;
import com.leadsgen.accounting.auth.dto.ResetPasswordRequest;
import com.leadsgen.accounting.auth.dto.UserPageResponse;
import com.leadsgen.accounting.auth.dto.UserResponse;
import java.util.UUID;

/** Quản lý tài khoản — chỉ quản trị viên dùng (xem SecurityConfig). */
public interface UserAdminService {

  /**
   * @param search tìm theo tên hiển thị hoặc email, không phân biệt hoa thường. Rỗng = lấy tất cả.
   */
  UserPageResponse list(String search, int page, int size);

  UserResponse create(CreateUserRequest request);

  /** Đặt lại mật khẩu cho người khác; mọi phiên đăng nhập của họ bị thu hồi. */
  void resetPassword(UUID userId, ResetPasswordRequest request);

  /**
   * Xoá tài khoản.
   *
   * @param actingUserId người đang thực hiện — dùng để chặn tự xoá chính mình.
   */
  void delete(UUID userId, UUID actingUserId);
}
