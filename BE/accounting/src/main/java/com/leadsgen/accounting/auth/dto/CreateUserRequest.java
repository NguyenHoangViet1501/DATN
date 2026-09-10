package com.leadsgen.accounting.auth.dto;

import com.leadsgen.accounting.auth.domain.RoleCode;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Set;

/**
 * Quản trị viên tạo tài khoản cho người khác (thay cho luồng tự đăng ký đã bỏ).
 *
 * @param roles vai trò gán cho tài khoản. Rỗng = chỉ {@link RoleCode#USER}. Người tạo phải nêu rõ
 *     vai trò thay vì để hệ thống đoán — tài khoản chỉ có USER thì không dùng được chức năng nào.
 */
public record CreateUserRequest(
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank
        @Size(min = 8, max = 72, message = "Mật khẩu phải có ít nhất 8 ký tự")
        @Pattern(
            regexp = "^(?=.*[A-Z])(?=.*[^A-Za-z0-9]).+$",
            message = "Mật khẩu phải có ít nhất 1 chữ hoa và 1 ký tự đặc biệt")
        String password,
    @Size(max = 255) String displayName,
    @NotNull Set<RoleCode> roles) {}
