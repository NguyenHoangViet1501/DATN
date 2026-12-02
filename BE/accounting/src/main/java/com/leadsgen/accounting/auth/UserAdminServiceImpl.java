package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.domain.Role;
import com.leadsgen.accounting.auth.domain.RoleCode;
import com.leadsgen.accounting.auth.domain.User;
import com.leadsgen.accounting.auth.domain.UserStatus;
import com.leadsgen.accounting.auth.dto.CreateUserRequest;
import com.leadsgen.accounting.auth.dto.ResetPasswordRequest;
import com.leadsgen.accounting.auth.dto.UserPageResponse;
import com.leadsgen.accounting.auth.dto.UserResponse;
import com.leadsgen.accounting.auth.security.RefreshTokenStore;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Quản lý tài khoản cho quản trị viên.
 *
 * <p>Hai bất biến được giữ ở đây, vì mất chúng là mất luôn đường vào hệ thống:
 *
 * <ul>
 *   <li>Không tự xoá chính mình.
 *   <li>Không xoá tài khoản ADMIN cuối cùng.
 * </ul>
 *
 * <p>Đổi mật khẩu / xoá tài khoản đều thu hồi refresh token của người đó. Access token đã phát vẫn
 * sống tới khi hết hạn (≤15 phút) — bản chất của JWT stateless, đổi lại mỗi request không phải hỏi
 * Redis.
 */
@Service
@RequiredArgsConstructor
public class UserAdminServiceImpl implements UserAdminService {

  private static final Logger log = LoggerFactory.getLogger(UserAdminServiceImpl.class);

  /** §1.10: mọi API danh sách phải phân trang; chặn size lớn để không kéo cả bảng về. */
  private static final int MAX_PAGE_SIZE = 100;

  private final UserRepository userRepository;
  private final RoleRepository roleRepository;
  private final PasswordEncoder passwordEncoder;
  private final RefreshTokenStore refreshTokenStore;
  private final ApplicationEventPublisher eventPublisher;

  @Override
  @Transactional(readOnly = true)
  public UserPageResponse list(String search, int page, int size) {
    int safeSize = Math.clamp(size, 1, MAX_PAGE_SIZE);
    int safePage = Math.max(page, 0);
    PageRequest pageable =
        PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));

    String keyword = search == null ? "" : search.trim();
    Page<User> result =
        keyword.isEmpty()
            ? userRepository.findAllBy(pageable)
            : userRepository.searchByEmailOrDisplayName(keyword, pageable);

    // Nạp roles cho cả trang bằng MỘT query. Truy cập lazy từng user sẽ sinh N query; còn fetch
    // join ngay trong query phân trang thì Hibernate cắt trang trong bộ nhớ (xem UserRepository).
    if (!result.isEmpty()) {
      userRepository.findAllWithRolesByIdIn(result.getContent().stream().map(User::getId).toList());
    }

    return new UserPageResponse(
        result.getContent().stream().map(UserResponse::from).toList(),
        safePage,
        safeSize,
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Override
  @Transactional
  public UserResponse create(CreateUserRequest request) {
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
            .roles(resolveRoles(request.roles()))
            .build();
    userRepository.save(user);
    log.info("Quản trị viên tạo tài khoản {} với vai trò {}", maskEmail(email), request.roles());
    // Listener gửi email chạy SAU commit (AFTER_COMMIT) → rollback thì không gửi.
    eventPublisher.publishEvent(
        new AccountCreatedEvent(
            email,
            user.getDisplayName(),
            request.password(),
            user.getRoles().stream().map(Role::getCode).collect(Collectors.toSet())));
    return UserResponse.from(user);
  }

  @Override
  @Transactional(readOnly = true)
  public boolean isEmailAvailable(String email) {
    String normalized = normalize(email);
    return normalized != null && !normalized.isEmpty() && !userRepository.existsByEmail(normalized);
  }

  @Override
  @Transactional
  public void resetPassword(UUID userId, ResetPasswordRequest request) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
    user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
    userRepository.save(user);
    // Mật khẩu bị người khác đặt lại thì phiên đang mở của chủ tài khoản không còn đáng tin.
    refreshTokenStore.revokeAll(userId);
    log.warn("Quản trị viên đặt lại mật khẩu cho {}", maskEmail(user.getEmail()));
  }

  @Override
  @Transactional
  public void delete(UUID userId, UUID actingUserId) {
    User user =
        userRepository
            .findWithRolesById(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

    if (userId.equals(actingUserId)) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR, "Không thể xoá chính tài khoản đang đăng nhập.");
    }
    if (isLastAdmin(user)) {
      throw new BusinessException(
          ErrorCode.VALIDATION_ERROR,
          "Không thể xoá tài khoản quản trị viên cuối cùng — sẽ không còn ai quản trị hệ thống.");
    }

    // Thu hồi trước khi xoá: xoá xong thì không còn id để dọn, refresh token sẽ nằm lại Redis
    // tới khi hết hạn và vẫn đổi được access token của một tài khoản không còn tồn tại.
    refreshTokenStore.revokeAll(userId);
    userRepository.delete(user);
    log.warn("Quản trị viên xoá tài khoản {}", maskEmail(user.getEmail()));
  }

  private boolean isLastAdmin(User user) {
    boolean isAdmin = user.getRoles().stream().anyMatch(r -> r.getCode() == RoleCode.ADMIN);
    return isAdmin && userRepository.findAllWithRolesByRolesCode(RoleCode.ADMIN).size() <= 1;
  }

  /** Vai trò rỗng → USER. Luôn kèm USER: mọi tài khoản đều cần các use case xác thực cơ bản. */
  private Set<Role> resolveRoles(Set<RoleCode> codes) {
    Set<RoleCode> wanted = new LinkedHashSet<>();
    wanted.add(RoleCode.USER);
    if (codes != null) {
      wanted.addAll(codes);
    }
    Set<Role> roles = new LinkedHashSet<>();
    for (RoleCode code : wanted) {
      roles.add(
          roleRepository
              .findByCode(code)
              .orElseThrow(() -> new BusinessException(ErrorCode.ROLE_NOT_FOUND)));
    }
    return roles;
  }

  private static String normalize(String email) {
    return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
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
