package com.leadsgen.accounting.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadsgen.accounting.auth.domain.User;
import com.leadsgen.accounting.auth.dto.ChangePasswordRequest;
import com.leadsgen.accounting.auth.dto.LoginRequest;
import com.leadsgen.accounting.auth.dto.RegisterRequest;
import com.leadsgen.accounting.auth.dto.UserResponse;
import com.leadsgen.accounting.shared.error.ErrorCode;
import com.leadsgen.accounting.shared.exception.BusinessException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

  @Mock private UserRepository userRepository;
  @Mock private PasswordEncoder passwordEncoder;
  @InjectMocks private AuthServiceImpl authService;

  @Test
  void register_hashesPassword_normalizesEmail() {
    when(userRepository.existsByEmail("a@x.com")).thenReturn(false);
    when(passwordEncoder.encode("secret123")).thenReturn("HASH");

    UserResponse res =
        authService.register(new RegisterRequest("  A@X.com ", "secret123", "Alice"));

    assertThat(res.email()).isEqualTo("a@x.com");
    ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
    verify(userRepository).save(captor.capture());
    assertThat(captor.getValue().getPasswordHash()).isEqualTo("HASH");
    assertThat(captor.getValue().getEmail()).isEqualTo("a@x.com");
  }

  @Test
  void register_emailExists_throwsWithCode() {
    when(userRepository.existsByEmail("a@x.com")).thenReturn(true);

    assertThatThrownBy(
            () -> authService.register(new RegisterRequest("a@x.com", "secret123", null)))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.EMAIL_ALREADY_EXISTS);
    verify(userRepository, never()).save(any());
  }

  @Test
  void login_success_updatesLastLogin() {
    User user = User.builder().email("a@x.com").passwordHash("HASH").build();
    when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("secret123", "HASH")).thenReturn(true);

    UserResponse res = authService.login(new LoginRequest("a@x.com", "secret123"));

    assertThat(res.email()).isEqualTo("a@x.com");
    assertThat(user.getLastLoginAt()).isNotNull();
    verify(userRepository).save(user);
  }

  @Test
  void login_wrongPassword_throwsInvalidCredentials() {
    User user = User.builder().email("a@x.com").passwordHash("HASH").build();
    when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("bad", "HASH")).thenReturn(false);

    assertThatThrownBy(() -> authService.login(new LoginRequest("a@x.com", "bad")))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
  }

  @Test
  void login_unknownEmail_throwsInvalidCredentials() {
    when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> authService.login(new LoginRequest("a@x.com", "secret123")))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
  }

  @Test
  void changePassword_success_setsNewHash() {
    User user = User.builder().email("a@x.com").passwordHash("OLD").build();
    when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("oldpass", "OLD")).thenReturn(true);
    when(passwordEncoder.encode("newpass12")).thenReturn("NEW");

    authService.changePassword(new ChangePasswordRequest("a@x.com", "oldpass", "newpass12"));

    assertThat(user.getPasswordHash()).isEqualTo("NEW");
    verify(userRepository).save(user);
  }

  @Test
  void changePassword_wrongOld_throwsInvalidCredentials() {
    User user = User.builder().email("a@x.com").passwordHash("OLD").build();
    when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("bad", "OLD")).thenReturn(false);

    assertThatThrownBy(
            () ->
                authService.changePassword(
                    new ChangePasswordRequest("a@x.com", "bad", "newpass12")))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.INVALID_CREDENTIALS);
  }

  @Test
  void changePassword_unknownEmail_throwsUserNotFound() {
    when(userRepository.findByEmail("a@x.com")).thenReturn(Optional.empty());

    assertThatThrownBy(
            () ->
                authService.changePassword(
                    new ChangePasswordRequest("a@x.com", "oldpass", "newpass12")))
        .isInstanceOf(BusinessException.class)
        .extracting(e -> ((BusinessException) e).getErrorCode())
        .isEqualTo(ErrorCode.USER_NOT_FOUND);
  }
}
