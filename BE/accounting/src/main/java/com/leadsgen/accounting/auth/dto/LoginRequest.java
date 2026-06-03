package com.leadsgen.accounting.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/** Đăng nhập: email + mật khẩu. */
public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}
