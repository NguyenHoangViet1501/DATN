package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.domain.User;
import com.leadsgen.accounting.auth.domain.UserStatus;
import com.leadsgen.accounting.auth.dto.ChangePasswordRequest;
import com.leadsgen.accounting.auth.dto.LoginRequest;
import com.leadsgen.accounting.auth.dto.TokenResponse;
import com.leadsgen.accounting.auth.dto.UserResponse;
import com.leadsgen.accounting.auth.security.JwtService;
import com.leadsgen.accounting.auth.security.RefreshTokenStore;
import com.leadsgen.accounting.auth.security.TokenType;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import io.jsonwebtoken.Claims;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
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
  private final JwtService jwtService;
  private final RefreshTokenStore refreshTokenStore;

  @Override
  @Transactional
  public TokenResponse login(LoginRequest request) {
    User user =
        userRepository
            .findWithRolesByEmail(normalize(request.email()))
            .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CREDENTIALS));
    if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
      throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
    }
    requireActive(user);
    user.setLastLoginAt(Instant.now());
    userRepository.save(user);
    log.info("Đăng nhập {}", maskEmail(user.getEmail()));
    return issueTokens(user);
  }

  @Override
  @Transactional(readOnly = true)
  public TokenResponse refresh(String refreshToken) {
    Claims claims = jwtService.parse(refreshToken, TokenType.REFRESH);
    if (claims == null || claims.getId() == null) {
      throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
    }
    UUID jti = UUID.fromString(claims.getId());
    UUID userId = refreshTokenStore.findUserId(jti);
    // Chữ ký đúng nhưng không có bản ghi ⇒ đã đăng xuất hoặc đã dùng để refresh lần trước.
    if (userId == null || !userId.toString().equals(claims.getSubject())) {
      throw new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID);
    }

    // Đọc lại quyền từ DB, KHÔNG lấy từ token cũ: người vừa bị hạ quyền không được tự gia hạn
    // quyền cũ qua đường refresh.
    User user =
        userRepository
            .findWithRolesById(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.REFRESH_TOKEN_INVALID));
    requireActive(user);

    // Rotation: token vừa dùng bị thu hồi ngay, mỗi refresh token chỉ dùng được một lần.
    refreshTokenStore.revoke(jti, userId);
    return issueTokens(user);
  }

  @Override
  public void logout(String refreshToken) {
    Claims claims = jwtService.parse(refreshToken, TokenType.REFRESH);
    if (claims == null || claims.getId() == null) {
      // Token hỏng/hết hạn: mục đích của người dùng đã đạt, không có gì để thu hồi.
      return;
    }
    refreshTokenStore.revoke(UUID.fromString(claims.getId()), UUID.fromString(claims.getSubject()));
    log.info("Đăng xuất user {}", claims.getSubject());
  }

  @Override
  @Transactional
  public void changePassword(UUID userId, ChangePasswordRequest request) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    if (!passwordEncoder.matches(request.oldPassword(), user.getPasswordHash())) {
      throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
    }
    user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
    userRepository.save(user);
    // Đổi mật khẩu thường là phản ứng khi nghi bị lộ → đá mọi phiên khác ra, kể cả phiên của kẻ
    // đang giữ refresh token cũ.
    refreshTokenStore.revokeAll(userId);
    log.info("Đổi mật khẩu user {}", maskEmail(user.getEmail()));
  }

  @Override
  @Transactional(readOnly = true)
  public UserResponse currentUser(UUID userId) {
    return userRepository
        .findWithRolesById(userId)
        .map(UserResponse::from)
        .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
  }

  private TokenResponse issueTokens(User user) {
    UUID jti = UUID.randomUUID();
    String accessToken = jwtService.issueAccessToken(user);
    String refreshToken = jwtService.issueRefreshToken(user, jti);
    refreshTokenStore.save(jti, user.getId(), jwtService.refreshTtl());
    return TokenResponse.of(
        accessToken, refreshToken, jwtService.accessTtlSeconds(), UserResponse.from(user));
  }

  /** Khoá/vô hiệu hoá phải chặn ở cả đăng nhập lẫn refresh, nếu không phiên cũ vẫn sống tiếp. */
  private static void requireActive(User user) {
    if (user.getStatus() != UserStatus.ACTIVE) {
      throw new BusinessException(ErrorCode.ACCOUNT_NOT_ACTIVE);
    }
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
