package com.leadsgen.accounting.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.auth.AdminAccountInitializer.AdminAccountProperties;
import com.leadsgen.accounting.auth.domain.Role;
import com.leadsgen.accounting.auth.domain.RoleCode;
import com.leadsgen.accounting.auth.domain.User;
import com.leadsgen.accounting.auth.domain.UserStatus;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Hệ thống phải có ĐÚNG MỘT admin. Rủi ro lớn nhất của lớp này là hạ quyền người khác trong khi
 * chưa chắc chắn có admin thay thế — mất hết admin thì không ai vào lại được nữa. Các test dưới
 * khoá chặt thứ tự đó.
 */
@ExtendWith(MockitoExtension.class)
class AdminAccountInitializerTest {

  @Mock private UserRepository userRepository;
  @Mock private RoleRepository roleRepository;
  @Mock private PasswordEncoder passwordEncoder;

  private Role adminRole;
  private Role userRole;

  @BeforeEach
  void setUp() {
    adminRole = role(RoleCode.ADMIN);
    userRole = role(RoleCode.USER);
    lenient().when(roleRepository.findByCode(RoleCode.ADMIN)).thenReturn(Optional.of(adminRole));
    lenient().when(roleRepository.findByCode(RoleCode.USER)).thenReturn(Optional.of(userRole));
  }

  private static Role role(RoleCode code) {
    return Role.builder().id(UUID.randomUUID()).code(code).name(code.name()).build();
  }

  private static User user(String email, Role... roles) {
    return User.builder()
        .id(UUID.randomUUID())
        .email(email)
        .passwordHash("HASH")
        .status(UserStatus.ACTIVE)
        .roles(new LinkedHashSet<>(Set.of(roles)))
        .build();
  }

  private AdminAccountInitializer initializer(AdminAccountProperties props) {
    return new AdminAccountInitializer(props, userRepository, roleRepository, passwordEncoder);
  }

  private static AdminAccountProperties props(String email, String password) {
    return new AdminAccountProperties(email, password, null, true);
  }

  @Test
  void chuaCoTaiKhoan_thiTaoMoiVoiQuyenAdmin() {
    when(userRepository.findWithRolesByEmail("admin@costmatch.local")).thenReturn(Optional.empty());
    when(userRepository.findAllWithRolesByRolesCode(RoleCode.ADMIN)).thenReturn(List.of());
    when(passwordEncoder.encode("Adm1n@12345")).thenReturn("HASHED");

    initializer(props("admin@costmatch.local", "Adm1n@12345")).run(null);

    ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).save(captor.capture());
    User created = captor.getValue();
    assertThat(created.getEmail()).isEqualTo("admin@costmatch.local");
    assertThat(created.getPasswordHash()).isEqualTo("HASHED");
    assertThat(created.getRoles()).extracting(Role::getCode).contains(RoleCode.ADMIN);
  }

  /** Email viết hoa trong .env không được tạo ra tài khoản thứ hai. */
  @Test
  void emailDuocChuanHoaVeChuThuong() {
    when(userRepository.findWithRolesByEmail("admin@costmatch.local")).thenReturn(Optional.empty());
    when(userRepository.findAllWithRolesByRolesCode(RoleCode.ADMIN)).thenReturn(List.of());
    when(passwordEncoder.encode(any())).thenReturn("HASHED");

    initializer(props("  Admin@CostMatch.Local ", "Adm1n@12345")).run(null);

    ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).save(captor.capture());
    assertThat(captor.getValue().getEmail()).isEqualTo("admin@costmatch.local");
  }

  @Test
  void adminKhacBiHaXuongUser_vanDungDuocNghiepVu() {
    User admin = user("admin@costmatch.local", adminRole);
    User cu = user("viet@gmail.com", adminRole, userRole);
    when(userRepository.findWithRolesByEmail("admin@costmatch.local")).thenReturn(Optional.of(admin));
    when(userRepository.findAllWithRolesByRolesCode(RoleCode.ADMIN)).thenReturn(List.of(admin, cu));

    initializer(props("admin@costmatch.local", null)).run(null);

    assertThat(cu.getRoles()).extracting(Role::getCode).doesNotContain(RoleCode.ADMIN);
    // Vẫn phải còn USER, nếu không họ mất luôn đường đăng nhập làm việc.
    assertThat(cu.getRoles()).extracting(Role::getCode).contains(RoleCode.USER);
    assertThat(admin.getRoles()).extracting(Role::getCode).contains(RoleCode.ADMIN);
  }

  /**
   * Điểm nguy hiểm nhất: nếu hạ quyền chạy trước khi có admin thay thế thì hệ thống mất sạch admin
   * và không ai vào lại được.
   */
  @Test
  void thieuMatKhau_khongTaoDuocAdmin_thiKHONGhaQuyenAiCa() {
    User cu = user("viet@gmail.com", adminRole);
    when(userRepository.findWithRolesByEmail("admin@costmatch.local")).thenReturn(Optional.empty());

    initializer(props("admin@costmatch.local", null)).run(null);

    verify(userRepository, never()).save(any());
    assertThat(cu.getRoles()).extracting(Role::getCode).contains(RoleCode.ADMIN);
  }

  /** Mật khẩu yếu cho tài khoản quyền cao nhất là không chấp nhận được. */
  @Test
  void matKhauKhongDatQuyTac_khongTaoVaKhongHaQuyen() {
    when(userRepository.findWithRolesByEmail("admin@costmatch.local")).thenReturn(Optional.empty());

    initializer(props("admin@costmatch.local", "yeu")).run(null);

    verify(userRepository, never()).save(any());
    verify(userRepository, never()).findAllWithRolesByRolesCode(any());
  }

  @Test
  void khongCauHinhEmail_thiKhongLamGiCa() {
    initializer(props("  ", "Adm1n@12345")).run(null);

    verify(userRepository, never()).save(any());
    verify(userRepository, never()).findAllWithRolesByRolesCode(any());
  }

  /** Admin duy nhất mà bị khoá thì cả hệ thống không ai vào được. */
  @Test
  void adminBiKhoa_thiDuocMoKhoaLai() {
    User admin = user("admin@costmatch.local", adminRole);
    admin.setStatus(UserStatus.LOCKED);
    when(userRepository.findWithRolesByEmail("admin@costmatch.local")).thenReturn(Optional.of(admin));
    when(userRepository.findAllWithRolesByRolesCode(RoleCode.ADMIN)).thenReturn(List.of(admin));

    initializer(props("admin@costmatch.local", null)).run(null);

    assertThat(admin.getStatus()).isEqualTo(UserStatus.ACTIVE);
  }

  /** Chạy lại nhiều lần (mỗi lần khởi động) không được đổi mật khẩu đã có. */
  @Test
  void chayLai_khongGhiDeMatKhauDaCo() {
    User admin = user("admin@costmatch.local", adminRole);
    when(userRepository.findWithRolesByEmail("admin@costmatch.local")).thenReturn(Optional.of(admin));
    when(userRepository.findAllWithRolesByRolesCode(RoleCode.ADMIN)).thenReturn(List.of(admin));

    initializer(props("admin@costmatch.local", "MatKhau@Khac1")).run(null);

    assertThat(admin.getPasswordHash()).isEqualTo("HASH");
    verify(passwordEncoder, never()).encode(any());
  }

  @Test
  void tatEnforceSingle_thiGiuNguyenCacAdminKhac() {
    User admin = user("admin@costmatch.local", adminRole);
    when(userRepository.findWithRolesByEmail("admin@costmatch.local")).thenReturn(Optional.of(admin));

    initializer(new AdminAccountProperties("admin@costmatch.local", null, null, false)).run(null);

    verify(userRepository, never()).findAllWithRolesByRolesCode(any());
  }
}
