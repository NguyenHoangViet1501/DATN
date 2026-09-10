package com.leadsgen.accounting.auth.security;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * Danh sách refresh token còn hiệu lực, lưu trên Redis.
 *
 * <p>Lý do phải có: JWT là stateless — chữ ký hợp lệ thì server chấp nhận, không có cách nào từ
 * chối một token đã phát ra. Muốn "Đăng xuất" (use case §2.1) thu hồi được thật thì phải có một
 * danh sách ở phía server. Ở đây chỉ theo dõi refresh token: access token hạn ngắn (15 phút) nên
 * chấp nhận để nó tự hết hạn, đổi lại mỗi request không phải hỏi Redis.
 *
 * <p>Hai khoá cho mỗi phiên:
 *
 * <ul>
 *   <li>{@code auth:refresh:<jti>} → userId. Bản ghi chính, TTL = hạn refresh token nên Redis tự
 *       dọn, không cần job quét rác.
 *   <li>{@code auth:refresh:user:<userId>} → SET các jti. Chỉ để "đăng xuất mọi thiết bị" và để
 *       thu hồi hàng loạt khi hạ quyền một người.
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenStore {

  private static final Logger log = LoggerFactory.getLogger(RefreshTokenStore.class);

  private static final String TOKEN_KEY = "auth:refresh:";
  private static final String USER_KEY = "auth:refresh:user:";

  private final StringRedisTemplate redis;

  public void save(UUID jti, UUID userId, Duration ttl) {
    redis.opsForValue().set(TOKEN_KEY + jti, userId.toString(), ttl);
    String userKey = USER_KEY + userId;
    redis.opsForSet().add(userKey, jti.toString());
    // TTL của SET phải ≥ TTL token dài nhất trong đó, nếu không SET biến mất trước và
    // "đăng xuất mọi thiết bị" sẽ bỏ sót phiên còn sống.
    redis.expire(userKey, ttl);
  }

  /** @return userId nếu jti còn hiệu lực, {@code null} nếu đã bị thu hồi / hết hạn / không tồn tại. */
  public UUID findUserId(UUID jti) {
    String value = redis.opsForValue().get(TOKEN_KEY + jti);
    if (value == null) {
      return null;
    }
    try {
      return UUID.fromString(value);
    } catch (IllegalArgumentException ex) {
      // Giá trị rác (ai đó ghi tay vào Redis) — coi như không hợp lệ thay vì để 500 lọt ra API.
      log.warn("Bản ghi refresh token hỏng ở khoá {}", TOKEN_KEY + jti);
      return null;
    }
  }

  public void revoke(UUID jti, UUID userId) {
    redis.delete(TOKEN_KEY + jti);
    redis.opsForSet().remove(USER_KEY + userId, jti.toString());
  }

  /** Đăng xuất mọi thiết bị: dùng khi đổi mật khẩu hoặc khi thay đổi quyền của một người. */
  public void revokeAll(UUID userId) {
    String userKey = USER_KEY + userId;
    Set<String> jtis = redis.opsForSet().members(userKey);
    if (jtis != null && !jtis.isEmpty()) {
      redis.delete(jtis.stream().map(TOKEN_KEY::concat).toList());
    }
    redis.delete(userKey);
    log.info("Thu hồi toàn bộ refresh token của user {}", userId);
  }
}
