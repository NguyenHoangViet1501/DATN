package com.leadsgen.accounting.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Đăng ký: email + mật khẩu (tối thiểu 8 ký tự). displayName tùy chọn. */
public record RegisterRequest(
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank @Size(min = 8, max = 72) String password,
    @Size(max = 255) String displayName) {}
