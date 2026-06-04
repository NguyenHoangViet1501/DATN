package com.leadsgen.accounting.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Đăng ký: email + mật khẩu (≥8 ký tự, ≥1 chữ hoa, ≥1 ký tự đặc biệt). displayName tùy chọn. */
public record RegisterRequest(
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank
        @Size(min = 8, max = 72, message = "Mật khẩu phải có ít nhất 8 ký tự")
        @Pattern(
            regexp = "^(?=.*[A-Z])(?=.*[^A-Za-z0-9]).+$",
            message = "Mật khẩu phải có ít nhất 1 chữ hoa và 1 ký tự đặc biệt")
        String password,
    @Size(max = 255) String displayName) {}
