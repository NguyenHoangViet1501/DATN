package com.leadsgen.accounting.auth.dto;

import com.leadsgen.accounting.auth.domain.User;
import java.time.Instant;

/** Thông tin user trả về (KHÔNG bao giờ chứa password_hash). */
public record UserResponse(
    String id,
    String email,
    String displayName,
    String status,
    String role,
    boolean emailVerified,
    Instant createdAt) {

  public static UserResponse from(User user) {
    return new UserResponse(
        user.getId() == null ? null : user.getId().toString(),
        user.getEmail(),
        user.getDisplayName(),
        user.getStatus() == null ? null : user.getStatus().name(),
        user.getRole(),
        user.isEmailVerified(),
        user.getCreatedAt());
  }
}
