package com.leadsgen.accounting.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Đổi mật khẩu: xác định user qua email + mật khẩu cũ (chưa có session/JWT), đặt mật khẩu mới. */
public record ChangePasswordRequest(
    @NotBlank @Email String email,
    @NotBlank String oldPassword,
    @NotBlank @Size(min = 8, max = 72) String newPassword) {}
