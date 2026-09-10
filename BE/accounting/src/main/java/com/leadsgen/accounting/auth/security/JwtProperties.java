package com.leadsgen.accounting.auth.security;

import jakarta.validation.constraints.NotBlank;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Cấu hình JWT. Secret KHÔNG để trong yml (§0.3) — lấy từ env {@code JWT_SECRET}.
 *
 * @param secret khoá ký HS256. Tối thiểu 32 byte, nếu ngắn hơn JJWT ném lỗi lúc khởi động (cố ý:
 *     thà app không lên còn hơn chạy với khoá yếu).
 * @param accessTtl hạn access token — ngắn, vì token stateless không thu hồi được trước hạn.
 * @param refreshTtl hạn refresh token — dài, nhưng thu hồi được vì có bản ghi trong Redis.
 * @param issuer giá trị claim {@code iss}, dùng để từ chối token của hệ thống khác.
 */
@Validated
@ConfigurationProperties(prefix = "security.jwt")
public record JwtProperties(
    @NotBlank String secret, Duration accessTtl, Duration refreshTtl, String issuer) {

  public JwtProperties {
    accessTtl = accessTtl == null ? Duration.ofMinutes(15) : accessTtl;
    refreshTtl = refreshTtl == null ? Duration.ofDays(7) : refreshTtl;
    issuer = issuer == null || issuer.isBlank() ? "costmatch-accounting" : issuer;
  }
}
