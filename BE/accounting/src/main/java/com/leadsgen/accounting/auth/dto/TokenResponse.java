package com.leadsgen.accounting.auth.dto;

/**
 * Kết quả đăng nhập / cấp lại token.
 *
 * <p>{@code expiresIn} là số giây còn sống của access token — FE dùng để chủ động gọi refresh
 * trước khi hết hạn thay vì đợi nhận 401 rồi mới thử lại.
 *
 * <p>Jackson cấu hình SNAKE_CASE toàn cục nên ra wire là {@code access_token}, {@code
 * refresh_token}, {@code token_type}, {@code expires_in}, {@code user}.
 */
public record TokenResponse(
    String accessToken, String refreshToken, String tokenType, long expiresIn, UserResponse user) {

  public static TokenResponse of(
      String accessToken, String refreshToken, long expiresIn, UserResponse user) {
    return new TokenResponse(accessToken, refreshToken, "Bearer", expiresIn, user);
  }
}
