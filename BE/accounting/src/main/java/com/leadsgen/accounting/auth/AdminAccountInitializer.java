package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.domain.Role;
import com.leadsgen.accounting.auth.domain.RoleCode;
import com.leadsgen.accounting.auth.domain.User;
import com.leadsgen.accounting.auth.domain.UserStatus;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bảo đảm hệ thống có ĐÚNG MỘT tài khoản quản trị, lấy từ cấu hình môi trường.
 *
 * <p>Vì sao cần: sau V117 mọi tài khoản có từ trước đều được nâng lên ADMIN — bắt buộc, nếu không
 * sẽ không còn ai vào được hệ thống. Nhưng "ai cũng là admin" không phải trạng thái muốn giữ lâu
 * dài. Lớp này chốt lại: một admin duy nhất do {@code ADMIN_EMAIL} chỉ định, những người từng là
 * admin chỉ còn {@link RoleCode#USER} — mất quyền quản lý tài khoản, nhưng vẫn dùng được toàn bộ
 * nghiệp vụ.
 *
 * <p>Thứ tự thực hiện có chủ đích: <b>tạo/xác nhận admin chỉ định TRƯỚC, hạ quyền người khác SAU</b>.
 * Làm ngược lại thì một lỗi ở bước tạo (thiếu cấu hình, mật khẩu không đạt) sẽ để hệ thống ở trạng
 * thái không còn admin nào.
 *
 * <p>Mật khẩu CHỈ được đặt lúc tạo mới. Đồng bộ lại mật khẩu theo {@code .env} ở mỗi lần khởi động
 * nghe có vẻ tiện, nhưng sẽ âm thầm ghi đè mật khẩu người dùng vừa tự đổi qua màn hình đổi mật khẩu.
 */
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(AdminAccountInitializer.AdminAccountProperties.class)
public class AdminAccountInitializer implements ApplicationRunner {

  private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

  private final AdminAccountProperties properties;
  private final UserRepository userRepository;
  private final RoleRepository roleRepository;
  private final PasswordEncoder passwordEncoder;

  /**
   * Cấu hình tài khoản quản trị.
   *
   * @param email email đăng nhập của admin. Bỏ trống = tắt hẳn cơ chế này (không tạo, không hạ
   *     quyền ai) — dùng cho môi trường test.
   * @param password mật khẩu ban đầu, CHỈ dùng khi tài khoản chưa tồn tại. Không để trong yml
   *     (§0.3), truyền qua env {@code ADMIN_PASSWORD}.
   * @param displayName tên hiển thị.
   * @param enforceSingle có hạ mọi admin khác xuống USER hay không.
   */
  @ConfigurationProperties(prefix = "security.admin")
  public record AdminAccountProperties(
      String email, String password, String displayName, Boolean enforceSingle) {

    public AdminAccountProperties {
      displayName = displayName == null || displayName.isBlank() ? "Quản trị viên" : displayName;
      enforceSingle = enforceSingle == null || enforceSingle;
    }

    boolean configured() {
      return email != null && !email.isBlank();
    }
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (!properties.configured()) {
      log.info("ADMIN_EMAIL chưa cấu hình — bỏ qua khởi tạo tài khoản quản trị.");
      return;
    }

    String email = properties.email().trim().toLowerCase(Locale.ROOT);
    Role adminRole = requireRole(RoleCode.ADMIN);

    Optional<User> existing = userRepository.findWithRolesByEmail(email);
    User admin = existing.isPresent() ? promote(existing.get(), adminRole) : create(email, adminRole);
    if (admin == null) {
      // create() đã log lý do. KHÔNG hạ quyền ai khi chưa chắc chắn có admin thay thế.
      return;
    }

    if (Boolean.TRUE.equals(properties.enforceSingle())) {
      demoteOtherAdmins(admin, adminRole);
    }
  }

  private User create(String email, Role adminRole) {
    String password = properties.password();
    if (password == null || password.isBlank()) {
      log.error(
          "Tài khoản quản trị {} chưa tồn tại nhưng ADMIN_PASSWORD trống — không tạo được. "
              + "Đặt ADMIN_PASSWORD trong .env rồi khởi động lại.",
          maskEmail(email));
      return null;
    }
    if (!meetsPasswordPolicy(password)) {
      // Chặn ngay thay vì tạo ra một tài khoản quyền cao nhất với mật khẩu yếu.
      log.error(
          "ADMIN_PASSWORD không đạt quy tắc (≥8 ký tự, ≥1 chữ hoa, ≥1 ký tự đặc biệt) — "
              + "không tạo tài khoản quản trị.");
      return null;
    }

    User admin =
        User.builder()
            .email(email)
            .passwordHash(passwordEncoder.encode(password))
            .displayName(properties.displayName())
            .status(UserStatus.ACTIVE)
            .roles(new LinkedHashSet<>(List.of(adminRole, requireRole(RoleCode.USER))))
            .build();
    userRepository.save(admin);
    log.warn(
        "Đã tạo tài khoản quản trị {} với mật khẩu từ ADMIN_PASSWORD. "
            + "ĐỔI MẬT KHẨU ngay sau lần đăng nhập đầu tiên.",
        maskEmail(email));
    return admin;
  }

  private User promote(User admin, Role adminRole) {
    if (admin.getRoles().stream().noneMatch(r -> r.getCode() == RoleCode.ADMIN)) {
      admin.getRoles().add(adminRole);
      userRepository.save(admin);
      log.info("Cấp lại quyền ADMIN cho {}", maskEmail(admin.getEmail()));
    }
    if (admin.getStatus() != UserStatus.ACTIVE) {
      // Admin duy nhất mà bị khoá thì không ai vào được hệ thống nữa.
      admin.setStatus(UserStatus.ACTIVE);
      userRepository.save(admin);
      log.warn("Mở khoá tài khoản quản trị {}", maskEmail(admin.getEmail()));
    }
    return admin;
  }

  /**
   * Hạ mọi admin khác xuống USER: vẫn dùng được toàn bộ nghiệp vụ (danh mục, import, đối soát),
   * chỉ mất quyền quản lý tài khoản. Luôn bù USER phòng trường hợp dữ liệu bị sửa tay khiến ai đó
   * chỉ có mỗi ADMIN — bỏ ADMIN mà không còn vai trò nào thì họ không đăng nhập vào đâu được.
   */
  private void demoteOtherAdmins(User keep, Role adminRole) {
    Role userRole = requireRole(RoleCode.USER);
    List<User> others =
        userRepository.findAllWithRolesByRolesCode(RoleCode.ADMIN).stream()
            .filter(u -> !u.getId().equals(keep.getId()))
            .toList();

    for (User user : others) {
      user.getRoles().removeIf(r -> r.getCode() == RoleCode.ADMIN);
      user.getRoles().add(userRole);
      userRepository.save(user);
      log.warn(
          "Hạ quyền {}: ADMIN → USER (chỉ giữ 1 admin duy nhất là {})",
          maskEmail(user.getEmail()),
          maskEmail(keep.getEmail()));
    }
    if (!others.isEmpty()) {
      log.warn(
          "Đã hạ quyền {} tài khoản. Quyền cũ còn hiệu lực tới khi access token của họ hết hạn "
              + "(≤15 phút); muốn ép ngay thì xoá refresh token của họ khỏi Redis.",
          others.size());
    }
  }

  private Role requireRole(RoleCode code) {
    return roleRepository
        .findByCode(code)
        .orElseThrow(
            () ->
                new IllegalStateException(
                    "Thiếu vai trò " + code + " trong bảng roles — migration V117 chưa chạy?"));
  }

  /** Cùng quy tắc với CreateUserRequest: ≥8 ký tự, ≥1 chữ hoa, ≥1 ký tự đặc biệt. */
  private static boolean meetsPasswordPolicy(String password) {
    return password.length() >= 8
        && password.length() <= 72
        && password.chars().anyMatch(Character::isUpperCase)
        && password.chars().anyMatch(c -> !Character.isLetterOrDigit(c));
  }

  /** Che email khi log (§1.18 không log PII đầy đủ). */
  private static String maskEmail(String email) {
    int at = email.indexOf('@');
    if (at <= 2) {
      return "***" + email.substring(Math.max(at, 0));
    }
    return email.substring(0, 2) + "***" + email.substring(at);
  }
}
