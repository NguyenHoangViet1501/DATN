package com.leadsgen.accounting.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Quản trị viên đặt lại mật khẩu cho người khác.
 *
 * <p>KHÔNG có {@code oldPassword}: quản trị viên đặt lại chính là để dùng khi người kia quên mật
 * khẩu cũ. Việc nhập 2 lần cho khớp là kiểm tra phía giao diện — server chỉ cần giá trị cuối cùng,
 * và vẫn áp cùng quy tắc độ mạnh như mọi nơi khác.
 */
public record ResetPasswordRequest(
    @NotBlank
        @Size(min = 8, max = 72, message = "Mật khẩu phải có ít nhất 8 ký tự")
        @Pattern(
            regexp = "^(?=.*[A-Z])(?=.*[^A-Za-z0-9]).+$",
            message = "Mật khẩu phải có ít nhất 1 chữ hoa và 1 ký tự đặc biệt")
        String newPassword) {}
