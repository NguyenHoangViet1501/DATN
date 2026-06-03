package com.leadsgen.accounting.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Mã hoá mật khẩu bằng BCrypt. Chỉ dùng spring-security-crypto (KHÔNG có servlet security filter) —
 * giai đoạn này chưa cần auth/JWT/phân quyền, chỉ cần hash mật khẩu khi đăng ký/đổi mật khẩu.
 */
@Configuration
public class CryptoConfig {

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }
}
