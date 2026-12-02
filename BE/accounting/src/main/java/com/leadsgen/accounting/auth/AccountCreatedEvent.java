package com.leadsgen.accounting.auth;

import com.leadsgen.accounting.auth.domain.RoleCode;
import java.util.Set;

/**
 * Phát khi quản trị viên tạo xong 1 tài khoản → gửi email thông tin đăng nhập (xem
 * notification.AccountCreatedMailListener). Listener chạy SAU KHI commit: transaction rollback thì
 * không có email nào báo một tài khoản không tồn tại.
 *
 * @param rawPassword mật khẩu gốc quản trị viên vừa đặt — chỉ sống trong bộ nhớ tới khi gửi mail,
 *     KHÔNG lưu, KHÔNG log (toString đã che).
 */
public record AccountCreatedEvent(
    String email, String displayName, String rawPassword, Set<RoleCode> roles) {

  public boolean isAdmin() {
    return roles != null && roles.contains(RoleCode.ADMIN);
  }

  @Override
  public String toString() {
    return "AccountCreatedEvent[roles=" + roles + "]";
  }
}
