package com.leadsgen.accounting.auth.security;

import com.leadsgen.accounting.auth.domain.Role;
import com.leadsgen.accounting.auth.domain.RoleCode;
import com.leadsgen.accounting.auth.domain.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Ký và đọc JWT (SYSTEM_DESIGN §17). HS256 với secret đối xứng — đủ cho hệ thống một service; đổi
 * sang RS256 khi cần bên thứ ba tự verify mà không được giữ khoá ký.
 *
 * <p>Access token mang sẵn {@code roles} để mỗi request không phải truy vấn DB. Đánh đổi: sửa quyền
 * của một người chỉ có hiệu lực sau khi access token cũ hết hạn (mặc định 15 phút) — chấp nhận
 * được, và có thể ép ngay bằng cách thu hồi refresh token của họ.
 */
@Service
public class JwtService {

  private static final Logger log = LoggerFactory.getLogger(JwtService.class);

  /** Tên claim tự đặt — không trùng claim chuẩn của RFC 7519. */
  static final String CLAIM_EMAIL = "email";

  static final String CLAIM_ROLES = "roles";
  static final String CLAIM_TYPE = "typ";

  private final JwtProperties properties;
  private final SecretKey key;

  public JwtService(JwtProperties properties) {
    this.properties = properties;
    // Ném IllegalArgumentException ngay lúc khởi động nếu secret < 32 byte (yêu cầu của HS256).
    this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
  }

  /** Access token: dùng cho mọi request. Mang định danh + quyền. */
  public String issueAccessToken(User user) {
    Instant now = Instant.now();
    return Jwts.builder()
        .subject(user.getId().toString())
        .issuer(properties.issuer())
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plus(properties.accessTtl())))
        .claim(CLAIM_TYPE, TokenType.ACCESS.name())
        .claim(CLAIM_EMAIL, user.getEmail())
        .claim(CLAIM_ROLES, roleCodes(user.getRoles()))
        .signWith(key)
        .compact();
  }

  /**
   * Refresh token: chỉ dùng để đổi lấy cặp token mới. KHÔNG mang roles — quyền phải đọc lại từ DB
   * lúc refresh, nếu không thì người bị hạ quyền vẫn tự gia hạn được quyền cũ mãi mãi.
   *
   * @param jti định danh duy nhất của token, là khoá bản ghi trong Redis để thu hồi được.
   */
  public String issueRefreshToken(User user, UUID jti) {
    Instant now = Instant.now();
    return Jwts.builder()
        .id(jti.toString())
        .subject(user.getId().toString())
        .issuer(properties.issuer())
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plus(properties.refreshTtl())))
        .claim(CLAIM_TYPE, TokenType.REFRESH.name())
        .signWith(key)
        .compact();
  }

  /**
   * Verify chữ ký + hạn + issuer + đúng loại token.
   *
   * @return claims nếu hợp lệ, {@code null} nếu không — cố ý không ném exception vì token hỏng là
   *     chuyện thường ngày ở filter, không phải sự kiện bất thường cần stacktrace.
   */
  public Claims parse(String token, TokenType expectedType) {
    try {
      Claims claims =
          Jwts.parser()
              .verifyWith(key)
              .requireIssuer(properties.issuer())
              .build()
              .parseSignedClaims(token)
              .getPayload();
      if (!expectedType.name().equals(claims.get(CLAIM_TYPE, String.class))) {
        log.debug("Token sai loại: cần {} nhưng nhận {}", expectedType, claims.get(CLAIM_TYPE));
        return null;
      }
      return claims;
    } catch (JwtException | IllegalArgumentException ex) {
      log.debug("Token không hợp lệ: {}", ex.getMessage());
      return null;
    }
  }

  public long accessTtlSeconds() {
    return properties.accessTtl().toSeconds();
  }

  public java.time.Duration refreshTtl() {
    return properties.refreshTtl();
  }

  static List<String> roleCodes(Set<Role> roles) {
    return roles.stream().map(Role::getCode).map(RoleCode::name).sorted().toList();
  }
}
