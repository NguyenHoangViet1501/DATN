package com.leadsgen.accounting.notification;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình email hệ thống ({@code app.mail.*}). Thông tin SMTP (host, tài khoản, mật khẩu) nằm ở
 * {@code spring.mail.*} — không trùng lặp ở đây.
 *
 * @param enabled false → bỏ qua gửi mail (máy dev chưa có SMTP vẫn tạo tài khoản bình thường).
 * @param from địa chỉ gửi; Gmail bắt buộc trùng tài khoản SMTP.
 * @param fromName tên người gửi hiển thị trong hộp thư.
 */
@ConfigurationProperties(prefix = "app.mail")
public record MailProperties(boolean enabled, String from, String fromName) {

  public MailProperties {
    fromName = fromName == null || fromName.isBlank() ? "CostMatch Accounting" : fromName;
  }
}
