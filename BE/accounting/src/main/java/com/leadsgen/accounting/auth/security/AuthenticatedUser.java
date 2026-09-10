package com.leadsgen.accounting.auth.security;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Principal đặt vào SecurityContext sau khi verify access token — dựng từ claim, KHÔNG truy vấn DB.
 *
 * <p>Cài {@link UserDetails} để dùng được với các tiện ích sẵn có của Spring Security. Trường
 * {@code password} luôn rỗng: request đã xác thực bằng chữ ký token, không có mật khẩu ở đây và
 * cũng không được để lộ hash ra SecurityContext.
 */
public record AuthenticatedUser(UUID id, String email, List<String> roles) implements UserDetails {

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return roles.stream()
        .map(role -> new SimpleGrantedAuthority(com.leadsgen.accounting.auth.domain.RoleCode.PREFIX + role))
        .map(GrantedAuthority.class::cast)
        .toList();
  }

  @Override
  public String getPassword() {
    return "";
  }

  @Override
  public String getUsername() {
    return email;
  }
}
