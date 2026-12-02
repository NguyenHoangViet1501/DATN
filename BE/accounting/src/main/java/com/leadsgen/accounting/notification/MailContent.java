package com.leadsgen.accounting.notification;

/**
 * Một email đã dựng xong, sẵn sàng gửi.
 *
 * @param plainText bản chữ thuần cho trình đọc mail không hiển thị HTML.
 */
public record MailContent(String to, String subject, String html, String plainText) {

  /** Không in nội dung (có mật khẩu) khi record bị log. */
  @Override
  public String toString() {
    return "MailContent[subject=" + subject + "]";
  }
}
