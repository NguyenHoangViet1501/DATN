package com.leadsgen.accounting.reconciliation.history;

import com.leadsgen.accounting.auth.security.AuthenticatedUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Email người dùng của request hiện tại — ghi vào lịch sử "ai làm". {@code null} khi chạy ngoài request. */
final class CurrentActor {

  private CurrentActor() {}

  static String email() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
      return user.email();
    }
    return null;
  }
}
