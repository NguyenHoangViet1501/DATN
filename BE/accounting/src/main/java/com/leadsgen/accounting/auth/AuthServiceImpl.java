package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.domain.User;
import com.leadsgen.accounting.auth.domain.UserStatus;
import com.leadsgen.accounting.auth.dto.ChangePasswordRequest;
import com.leadsgen.accounting.auth.dto.LoginRequest;
import com.leadsgen.accounting.auth.dto.RegisterRequest;
import com.leadsgen.accounting.auth.dto.UserResponse;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.time.Instant;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logic auth. Email chuẩn hoá lowercase+trim (chống trùng do hoa/thường). Mật khẩu hash BCrypt,
 * KHÔNG bao giờ trả/log mật khẩu. Lỗi đăng nhập gộp về INVALID_CREDENTIALS (không lộ email tồn
 * tại).
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

  private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);

  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;

  @Override
  @Transactional
  public UserResponse register(RegisterRequest request) {
    String email = normalize(request.email());
    if (userRepository.existsByEmail(email)) {
      throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
    }
    User user =
        User.builder()
            .email(email)
            .passwordHash(passwordEncoder.encode(request.password()))
            .displayName(request.displayName())
            .status(UserStatus.ACTIVE)
            .role("USER")
            .build();
    userRepository.save(user);
    log.info("Đăng ký user mới {}", maskEmail(email));
    return UserResponse.from(user);
  }

  @Override
  @Transactional
  public UserResponse login(LoginRequest request) {
    User user =
        userRepository
            .findByEmail(normalize(request.email()))
            .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));
    if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
      throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
    }
    user.setLastLoginAt(Instant.now());
    userRepository.save(user);
    return UserResponse.from(user);
  }

  @Override
  @Transactional
  public void changePassword(ChangePasswordRequest request) {
    User user =
        userRepository
            .findByEmail(normalize(request.email()))
            .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
      throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
    }
    user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
    userRepository.save(user);
    log.info("Đổi mật khẩu user {}", maskEmail(user.getEmail()));
  }

  private static String normalize(String email) {
    return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
  }

  /** Che email khi log (§1.18 không log PII đầy đủ): jo***@example.com. */
  private static String maskEmail(String email) {
    int at = email.indexOf('@');
    if (at <= 2) {
      return "***" + email.substring(Math.max(at, 0));
    }
    return email.substring(0, 2) + "***" + email.substring(at);
  }
}
