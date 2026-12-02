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

  /**
   * Tạo tài khoản. Sau khi commit, hệ thống gửi email thông tin đăng nhập tới chính email đó
   * (nền, không chặn request).
   */
  UserResponse create(CreateUserRequest request);

  /**
   * Email còn dùng được để tạo tài khoản không (so khớp không phân biệt hoa thường, như lúc tạo).
   * Chỉ để báo sớm trên form — {@link #create} vẫn tự kiểm tra lại.
   */
  boolean isEmailAvailable(String email);

  /** Đặt lại mật khẩu cho người khác; mọi phiên đăng nhập của họ bị thu hồi. */
  void resetPassword(UUID userId, ResetPasswordRequest request);

  /**
   * Xoá tài khoản.
   *
   * @param actingUserId người đang thực hiện — dùng để chặn tự xoá chính mình.
   */
  void delete(UUID userId, UUID actingUserId);
}
