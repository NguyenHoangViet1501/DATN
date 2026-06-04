package com.leadsgen.accounting.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Đổi mật khẩu: xác định user qua email + mật khẩu cũ (chưa có session/JWT), đặt mật khẩu mới. */
public record ChangePasswordRequest(
    @NotBlank @Email String email,
    @NotBlank String oldPassword,
    @NotBlank
        @Size(min = 8, max = 72, message = "Mật khẩu phải có ít nhất 8 ký tự")
        @Pattern(
            regexp = "^(?=.*[A-Z])(?=.*[^A-Za-z0-9]).+$",
            message = "Mật khẩu phải có ít nhất 1 chữ hoa và 1 ký tự đặc biệt")
        String newPassword) {}
