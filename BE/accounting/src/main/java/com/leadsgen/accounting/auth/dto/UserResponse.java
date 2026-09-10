package com.leadsgen.accounting.auth.dto;

import com.leadsgen.accounting.auth.domain.Role;
import com.leadsgen.accounting.auth.domain.RoleCode;
import com.leadsgen.accounting.auth.domain.User;
import java.time.Instant;
import java.util.List;

/** Thông tin user trả về (KHÔNG bao giờ chứa password_hash). */
public record UserResponse(
    String id,
    String email,
    String displayName,
    String status,
    List<String> roles,
    boolean emailVerified,
    Instant createdAt) {

  /**
   * Đọc {@code user.getRoles()} nên CHỈ gọi được khi roles đã nạp (dùng {@code
   * findWithRolesByEmail}) hoặc còn trong transaction — {@code open-in-view} đang tắt.
   */
  public static UserResponse from(User user) {
    return new UserResponse(
        user.getId() == null ? null : user.getId().toString(),
        user.getEmail(),
        user.getDisplayName(),
        user.getStatus() == null ? null : user.getStatus().name(),
        user.getRoles().stream().map(Role::getCode).map(RoleCode::name).sorted().toList(),
        user.isEmailVerified(),
        user.getCreatedAt());
  }
}
