package com.leadsgen.accounting.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Đổi mật khẩu. KHÔNG có trường email: người đổi được lấy từ access token, vì để client tự khai
 * mình là ai thì mọi luật phân quyền ở endpoint này đều vô nghĩa.
 */
public record ChangePasswordRequest(
    @NotBlank String oldPassword,
    @NotBlank
        @Size(min = 8, max = 72, message = "Mật khẩu phải có ít nhất 8 ký tự")
        @Pattern(
            regexp = "^(?=.*[A-Z])(?=.*[^A-Za-z0-9]).+$",
            message = "Mật khẩu phải có ít nhất 1 chữ hoa và 1 ký tự đặc biệt")
        String newPassword) {}
