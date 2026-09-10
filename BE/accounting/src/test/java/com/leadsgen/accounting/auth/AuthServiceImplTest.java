package com.leadsgen.accounting.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.auth.domain.Role;
import com.leadsgen.accounting.auth.domain.RoleCode;
import com.leadsgen.accounting.auth.domain.User;
import com.leadsgen.accounting.auth.domain.UserStatus;
import com.leadsgen.accounting.auth.dto.ChangePasswordRequest;
import com.leadsgen.accounting.auth.dto.LoginRequest;
import com.leadsgen.accounting.auth.dto.TokenResponse;
import com.leadsgen.accounting.auth.security.JwtProperties;
import com.leadsgen.accounting.auth.security.JwtService;
import com.leadsgen.accounting.auth.security.RefreshTokenStore;
import com.leadsgen.accounting.auth.security.TokenType;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import io.jsonwebtoken.Claims;
import java.time.Duration;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * JwtService dùng thật (không mock) để test kiểm luôn được token ký ra có đọc lại đúng không —
 * mock nó đi thì phần dễ sai nhất của luồng auth lại không ai kiểm.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

  private static final String SECRET = "test-secret-key-for-unit-test-at-least-32-bytes-long";

  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private RefreshTokenStore refreshTokenStore;

  private final JwtService jwtService =
      new JwtService(
          new JwtProperties(SECRET, Duration.ofMinutes(15), Duration.ofDays(7), "test-issuer"));

  private AuthServiceImpl authService() {
    return new AuthServiceImpl(userRepository, passwordEncoder, jwtService, refreshTokenStore);
  }

  private static Role role(RoleCode code) {
    return Role.builder().id(UUID.randomUUID()).code(code).name(code.name()).build();
  }

  private static User activeUser(RoleCode... codes) {
    Set<Role> roles = new LinkedHashSet<>();
    for (RoleCode code : codes) {
      roles.add(role(code));
    }
    return User.builder()
        .id(UUID.randomUUID())
        .email("a@x.com")
        .passwordHash("HASH")
        .status(UserStatus.ACTIVE)
        .roles(roles)
        .build();
  }

  // ---------- đăng nhập ----------

  @Test
  void login_traVeCapToken_vaLuuRefreshTokenDeThuHoiDuoc() {
    User user = activeUser(RoleCode.USER);
    when(userRepository.findWithRolesByEmail("a@x.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("secret123", "HASH")).thenReturn(true);

    TokenResponse res = authService().login(new LoginRequest("a@x.com", "secret123"));

    assertThat(res.tokenType()).isEqualTo("Bearer");
    assertThat(res.expiresIn()).isEqualTo(900);
    assertThat(res.user().roles()).containsExactly("USER");
    assertThat(user.getLastLoginAt()).isNotNull();
    verify(refreshTokenStore).save(any(UUID.class), eq(user.getId()), eq(Duration.ofDays(7)));
  }

  /** Access token phải mang sẵn quyền, nếu không mỗi request lại phải truy vấn DB. */
  @Test
  void login_accessTokenChuaDinhDanhVaQuyen() {
    User user = activeUser(RoleCode.ADMIN, RoleCode.USER);
    when(userRepository.findWithRolesByEmail("a@x.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(any(), any())).thenReturn(true);

    TokenResponse res = authService().login(new LoginRequest("a@x.com", "secret123"));

    Claims claims = jwtService.parse(res.accessToken(), TokenType.ACCESS);
    assertThat(claims).isNotNull();
    assertThat(claims.getSubject()).isEqualTo(user.getId().toString());
    assertThat(claims.get("email", String.class)).isEqualTo("a@x.com");
    assertThat(claims.get("roles", java.util.List.class)).containsExactly("ADMIN", "USER");
  }

  /** Refresh token dùng thay access token sẽ biến hạn 15 phút thành 7 ngày → phải bị từ chối. */
  @Test
  void refreshToken_khongDungDuocThayAccessToken() {
    User user = activeUser(RoleCode.ADMIN);
    when(userRepository.findWithRolesByEmail("a@x.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(any(), any())).thenReturn(true);

    TokenResponse res = authService().login(new LoginRequest("a@x.com", "secret123"));

    assertThat(jwtService.parse(res.refreshToken(), TokenType.ACCESS)).isNull();
    assertThat(jwtService.parse(res.accessToken(), TokenType.REFRESH)).isNull();
  }

  @Test
  void login_saiMatKhau_khongLoEmailCoTonTaiHayKhong() {
    User user = activeUser(RoleCode.USER);
    when(userRepository.findWithRolesByEmail("a@x.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(any(), any())).thenReturn(false);

    assertThatThrownBy(() -> authService().login(new LoginRequest("a@x.com", "sai")))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
  }

  @Test
  void login_taiKhoanBiKhoa_biChan() {
    User user = activeUser(RoleCode.USER);
    user.setStatus(UserStatus.LOCKED);
    when(userRepository.findWithRolesByEmail("a@x.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(any(), any())).thenReturn(true);

    assertThatThrownBy(() -> authService().login(new LoginRequest("a@x.com", "secret123")))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.ACCOUNT_NOT_ACTIVE);
  }

  // ---------- refresh ----------

  @Test
  void refresh_thuHoiTokenCu_vaCapCapMoi() {
    User user = activeUser(RoleCode.USER);
    UUID jti = UUID.randomUUID();
    String refreshToken = jwtService.issueRefreshToken(user, jti);
    when(refreshTokenStore.findUserId(jti)).thenReturn(user.getId());
    when(userRepository.findWithRolesById(user.getId())).thenReturn(Optional.of(user));

    TokenResponse res = authService().refresh(refreshToken);

    assertThat(res.accessToken()).isNotBlank();
    // Rotation: mỗi refresh token chỉ dùng được một lần.
    verify(refreshTokenStore).revoke(jti, user.getId());
    verify(refreshTokenStore).save(any(UUID.class), eq(user.getId()), any(Duration.class));
  }

  /** Chữ ký vẫn đúng nhưng đã đăng xuất ⇒ không còn bản ghi Redis ⇒ phải từ chối. */
  @Test
  void refresh_tokenDaThuHoi_biTuChoi() {
    User user = activeUser(RoleCode.USER);
    UUID jti = UUID.randomUUID();
    String refreshToken = jwtService.issueRefreshToken(user, jti);
    when(refreshTokenStore.findUserId(jti)).thenReturn(null);

    assertThatThrownBy(() -> authService().refresh(refreshToken))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.REFRESH_TOKEN_INVALID);
  }

  @Test
  void refresh_tokenRac_biTuChoi() {
    assertThatThrownBy(() -> authService().refresh("khong-phai-jwt"))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.REFRESH_TOKEN_INVALID);
  }

  /**
   * Điểm cốt lõi của refresh: quyền đọc lại từ DB. Nếu lấy từ token cũ thì người bị hạ quyền vẫn tự
   * gia hạn quyền cũ mãi mãi.
   */
  @Test
  void refresh_docLaiQuyenTuDb_khongLayTuTokenCu() {
    User user = activeUser(RoleCode.ADMIN);
    UUID jti = UUID.randomUUID();
    String refreshToken = jwtService.issueRefreshToken(user, jti);

    // Trong lúc token còn sống, quản trị viên hạ quyền người này xuống USER.
    user.setRoles(new LinkedHashSet<>(Set.of(role(RoleCode.USER))));
    when(refreshTokenStore.findUserId(jti)).thenReturn(user.getId());
    when(userRepository.findWithRolesById(user.getId())).thenReturn(Optional.of(user));

    TokenResponse res = authService().refresh(refreshToken);

    Claims claims = jwtService.parse(res.accessToken(), TokenType.ACCESS);
    assertThat(claims.get("roles", java.util.List.class)).containsExactly("USER");
  }

  @Test
  void refresh_taiKhoanBiKhoa_biChan() {
    User user = activeUser(RoleCode.USER);
    UUID jti = UUID.randomUUID();
    String refreshToken = jwtService.issueRefreshToken(user, jti);
    user.setStatus(UserStatus.DISABLED);
    when(refreshTokenStore.findUserId(jti)).thenReturn(user.getId());
    when(userRepository.findWithRolesById(user.getId())).thenReturn(Optional.of(user));

    assertThatThrownBy(() -> authService().refresh(refreshToken))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.ACCOUNT_NOT_ACTIVE);
  }

  // ---------- đăng xuất ----------

  @Test
  void logout_thuHoiDungPhienDo() {
    User user = activeUser(RoleCode.USER);
    UUID jti = UUID.randomUUID();

    authService().logout(jwtService.issueRefreshToken(user, jti));

    verify(refreshTokenStore).revoke(jti, user.getId());
  }

  /** Token hỏng: mục đích của người dùng đã đạt, không được ném lỗi vào mặt họ. */
  @Test
  void logout_tokenRac_khongNemLoi() {
    authService().logout("khong-phai-jwt");

    verify(refreshTokenStore, never()).revoke(any(), any());
  }

  // ---------- đổi mật khẩu ----------

  @Test
  void changePassword_dungUserTuToken_vaDangXuatMoiPhienKhac() {
    User user = activeUser(RoleCode.USER);
    when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("cu", "HASH")).thenReturn(true);
    when(passwordEncoder.encode("Moi@12345")).thenReturn("HASH_MOI");

    authService().changePassword(user.getId(), new ChangePasswordRequest("cu", "Moi@12345"));

    assertThat(user.getPasswordHash()).isEqualTo("HASH_MOI");
    // Đổi mật khẩu thường là phản ứng khi nghi bị lộ → phiên cũ phải chết theo.
    verify(refreshTokenStore).revokeAll(user.getId());
  }

  @Test
  void changePassword_saiMatKhauCu_khongDoiVaKhongDangXuat() {
    User user = activeUser(RoleCode.USER);
    when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    when(passwordEncoder.matches(any(), any())).thenReturn(false);

    assertThatThrownBy(
            () -> authService().changePassword(user.getId(), new ChangePasswordRequest("sai", "Moi@12345")))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
    assertThat(user.getPasswordHash()).isEqualTo("HASH");
    verify(refreshTokenStore, never()).revokeAll(any());
  }
}
