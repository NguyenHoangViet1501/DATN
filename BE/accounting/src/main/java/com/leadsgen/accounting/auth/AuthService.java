package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.dto.ChangePasswordRequest;
import com.leadsgen.accounting.auth.dto.LoginRequest;
import com.leadsgen.accounting.auth.dto.RegisterRequest;
import com.leadsgen.accounting.auth.dto.UserResponse;

/** Đăng ký / đăng nhập / đổi mật khẩu. Chưa JWT/phân quyền; mật khẩu hash BCrypt. */
public interface AuthService {

  UserResponse register(RegisterRequest request);

  UserResponse login(LoginRequest request);

  void changePassword(ChangePasswordRequest request);
}
