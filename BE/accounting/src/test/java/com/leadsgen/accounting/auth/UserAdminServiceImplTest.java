package com.leadsgen.accounting.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.auth.domain.Role;
import com.leadsgen.accounting.auth.domain.RoleCode;
import com.leadsgen.accounting.auth.domain.User;
import com.leadsgen.accounting.auth.domain.UserStatus;
import com.leadsgen.accounting.auth.dto.CreateUserRequest;
import com.leadsgen.accounting.auth.dto.ResetPasswordRequest;
import com.leadsgen.accounting.auth.dto.UserPageResponse;
import com.leadsgen.accounting.auth.security.RefreshTokenStore;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Hai bất biến quan trọng nhất ở đây là chống tự khoá cửa: không tự xoá mình, không xoá admin cuối
 * cùng. Mất một trong hai là hệ thống còn dữ liệu nhưng không ai vào quản trị được nữa.
 */
@ExtendWith(MockitoExtension.class)
class UserAdminServiceImplTest {

  @Mock private UserRepository userRepository;
  @Mock private RoleRepository roleRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @Mock private RefreshTokenStore refreshTokenStore;
  @Mock private ApplicationEventPublisher eventPublisher;
  @InjectMocks private UserAdminServiceImpl service;

  private Role userRole;
  private Role adminRole;

  @BeforeEach
  void setUp() {
    userRole = role(RoleCode.USER);
    adminRole = role(RoleCode.ADMIN);
    lenient().when(roleRepository.findByCode(RoleCode.USER)).thenReturn(Optional.of(userRole));
    lenient().when(roleRepository.findByCode(RoleCode.ADMIN)).thenReturn(Optional.of(adminRole));
  }

  private static Role role(RoleCode code) {
    return Role.builder().id(UUID.randomUUID()).code(code).name(code.name()).build();
  }

  private static User user(String email, Role... roles) {
    return User.builder()
        .id(UUID.randomUUID())
        .email(email)
        .passwordHash("HASH")
        .displayName(email)
        .status(UserStatus.ACTIVE)
        .roles(new LinkedHashSet<>(Set.of(roles)))
        .build();
  }

  // ---------- danh sách + tìm kiếm ----------

  @Test
  void list_khongCoTuKhoa_thiLayTatCa() {
    User u = user("a@x.com", userRole);
    when(userRepository.findAllBy(any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(u), PageRequest.of(0, 20), 1));
    when(userRepository.findAllWithRolesByIdIn(any())).thenReturn(List.of(u));

    UserPageResponse res = service.list("  ", 0, 20);

    assertThat(res.items()).hasSize(1);
    assertThat(res.totalElements()).isEqualTo(1);
    verify(userRepository, never()).searchByEmailOrDisplayName(any(), any());
  }

  @Test
  void list_coTuKhoa_thiTimTheoEmailHoacTen() {
    User u = user("viet@gmail.com", userRole);
    when(userRepository.searchByEmailOrDisplayName(any(), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(u), PageRequest.of(0, 20), 1));
    when(userRepository.findAllWithRolesByIdIn(any())).thenReturn(List.of(u));

    service.list("  viet  ", 0, 20);

    ArgumentCaptor<String> kw = ArgumentCaptor.forClass(String.class);
    verify(userRepository).searchByEmailOrDisplayName(kw.capture(), any(Pageable.class));
    assertThat(kw.getValue()).isEqualTo("viet");
  }

  /** size do client gửi, không được để kéo cả bảng về (§1.10). */
  @Test
  void list_sizeQuaLon_biChanVe100() {
    when(userRepository.findAllBy(any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 100), 0));

    UserPageResponse res = service.list(null, -5, 100_000);

    assertThat(res.size()).isEqualTo(100);
    assertThat(res.page()).isZero();
  }

  // ---------- tạo ----------

  @Test
  void create_hashMatKhau_chuanHoaEmail_vaGanVaiTro() {
    when(userRepository.existsByEmail("a@x.com")).thenReturn(false);
    when(passwordEncoder.encode("Matkhau@1")).thenReturn("HASHED");

    service.create(new CreateUserRequest("  A@X.com ", "Matkhau@1", "Anh A", Set.of(RoleCode.USER)));

    ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).save(captor.capture());
    User created = captor.getValue();
    assertThat(created.getEmail()).isEqualTo("a@x.com");
    assertThat(created.getPasswordHash()).isEqualTo("HASHED");
    assertThat(created.getRoles()).extracting(Role::getCode).contains(RoleCode.USER);
  }

  /** Mọi tài khoản đều cần USER để dùng được các use case xác thực cơ bản. */
  @Test
  void create_luonKemVaiTroUser() {
    when(userRepository.existsByEmail(any())).thenReturn(false);
    when(passwordEncoder.encode(any())).thenReturn("HASHED");

    service.create(new CreateUserRequest("a@x.com", "Matkhau@1", null, Set.of(RoleCode.ADMIN)));

    ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).save(captor.capture());
    assertThat(captor.getValue().getRoles())
        .extracting(Role::getCode)
        .containsExactlyInAnyOrder(RoleCode.USER, RoleCode.ADMIN);
  }

  @Test
  void create_emailDaTonTai_thiBaoLoi() {
    when(userRepository.existsByEmail("a@x.com")).thenReturn(true);

    assertThatThrownBy(
            () -> service.create(new CreateUserRequest("a@x.com", "Matkhau@1", null, Set.of())))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS);
    verify(userRepository, never()).save(any());
    verify(eventPublisher, never()).publishEvent(any());
  }

  /** Email thông tin đăng nhập cần mật khẩu gốc (chưa hash) và email đã chuẩn hoá. */
  @Test
  void create_phatSuKienDeGuiEmailThongTinDangNhap() {
    when(userRepository.existsByEmail("a@x.com")).thenReturn(false);
    when(passwordEncoder.encode("Matkhau@1")).thenReturn("HASHED");

    service.create(
        new CreateUserRequest(" A@X.com ", "Matkhau@1", "Anh A", Set.of(RoleCode.ADMIN)));

    ArgumentCaptor<AccountCreatedEvent> captor = ArgumentCaptor.forClass(AccountCreatedEvent.class);
    verify(eventPublisher).publishEvent(captor.capture());
    AccountCreatedEvent event = captor.getValue();
    assertThat(event.email()).isEqualTo("a@x.com");
    assertThat(event.rawPassword()).isEqualTo("Matkhau@1");
    assertThat(event.displayName()).isEqualTo("Anh A");
    assertThat(event.isAdmin()).isTrue();
    assertThat(event.toString()).doesNotContain("Matkhau@1");
  }

  // ---------- kiểm tra email khi đang gõ ----------

  @Test
  void isEmailAvailable_chuanHoaTruocKhiTra() {
    when(userRepository.existsByEmail("a@x.com")).thenReturn(true);
    when(userRepository.existsByEmail("b@x.com")).thenReturn(false);

    assertThat(service.isEmailAvailable("  A@X.com ")).isFalse();
    assertThat(service.isEmailAvailable("b@x.com")).isTrue();
  }

  @Test
  void isEmailAvailable_rong_thiKhongHopLe() {
    assertThat(service.isEmailAvailable("   ")).isFalse();
    assertThat(service.isEmailAvailable(null)).isFalse();
    verify(userRepository, never()).existsByEmail(any());
  }

  // ---------- đặt lại mật khẩu ----------

  @Test
  void resetPassword_doiHash_vaThuHoiMoiPhienCuaNguoiDo() {
    User u = user("a@x.com", userRole);
    when(userRepository.findById(u.getId())).thenReturn(Optional.of(u));
    when(passwordEncoder.encode("Matkhau@Moi1")).thenReturn("HASH_MOI");

    service.resetPassword(u.getId(), new ResetPasswordRequest("Matkhau@Moi1"));

    assertThat(u.getPasswordHash()).isEqualTo("HASH_MOI");
    // Mật khẩu bị người khác đặt lại thì phiên đang mở của chủ tài khoản không còn đáng tin.
    verify(refreshTokenStore).revokeAll(u.getId());
  }

  // ---------- xoá ----------

  @Test
  void delete_thuHoiPhienRoiMoiXoa() {
    User admin = user("admin@x.com", adminRole);
    User target = user("b@x.com", userRole);
    when(userRepository.findWithRolesById(target.getId())).thenReturn(Optional.of(target));

    service.delete(target.getId(), admin.getId());

    verify(refreshTokenStore).revokeAll(target.getId());
    verify(userRepository).delete(target);
  }

  @Test
  void delete_chinhMinh_biChan() {
    User me = user("admin@x.com", adminRole);
    when(userRepository.findWithRolesById(me.getId())).thenReturn(Optional.of(me));

    assertThatThrownBy(() -> service.delete(me.getId(), me.getId()))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("chính tài khoản đang đăng nhập");
    verify(userRepository, never()).delete(any());
  }

  /** Xoá được admin cuối cùng thì hệ thống còn dữ liệu nhưng không ai quản trị được nữa. */
  @Test
  void delete_adminCuoiCung_biChan() {
    User onlyAdmin = user("admin@x.com", adminRole);
    User someoneElse = user("other@x.com", adminRole);
    when(userRepository.findWithRolesById(onlyAdmin.getId())).thenReturn(Optional.of(onlyAdmin));
    when(userRepository.findAllWithRolesByRolesCode(RoleCode.ADMIN)).thenReturn(List.of(onlyAdmin));

    assertThatThrownBy(() -> service.delete(onlyAdmin.getId(), someoneElse.getId()))
        .isInstanceOf(BusinessException.class)
        .hasMessageContaining("quản trị viên cuối cùng");
    verify(userRepository, never()).delete(any());
  }

  @Test
  void delete_conAdminKhac_thiVanXoaDuoc() {
    User admin1 = user("admin1@x.com", adminRole);
    User admin2 = user("admin2@x.com", adminRole);
    when(userRepository.findWithRolesById(admin1.getId())).thenReturn(Optional.of(admin1));
    when(userRepository.findAllWithRolesByRolesCode(RoleCode.ADMIN))
        .thenReturn(List.of(admin1, admin2));

    service.delete(admin1.getId(), admin2.getId());

    verify(userRepository).delete(admin1);
  }

  @Test
  void delete_khongTonTai_thiBaoNotFound() {
    UUID id = UUID.randomUUID();
    when(userRepository.findWithRolesById(id)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.delete(id, UUID.randomUUID()))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.USER_NOT_FOUND);
  }
}
