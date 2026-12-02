package com.leadsgen.accounting.notification;

import com.leadsgen.accounting.auth.AccountCreatedEvent;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.Map;
import org.springframework.web.util.HtmlUtils;

/**
 * Dựng email "Tài khoản đã được tạo" từ template {@code mail/account-created.html}.
 *
 * <p>Thuần: không gửi, không đọc DB — test bằng {@code new}. Mọi giá trị chèn vào HTML đều được
 * escape (tên hiển thị do người nhập, không tin được).
 */
public final class AccountCreatedMailComposer {

  static final String TEMPLATE_PATH = "/mail/account-created.html";
  static final String SUBJECT = "Thông tin đăng nhập tài khoản CostMatch Accounting của bạn";

  private final String template;

  public AccountCreatedMailComposer() {
    this(loadTemplate());
  }

  AccountCreatedMailComposer(String template) {
    this.template = template;
  }

  public MailContent compose(AccountCreatedEvent event) {
    String name = displayNameOf(event);
    String role = roleLabelOf(event);
    Map<String, String> values =
        Map.of(
            "displayName", name,
            "email", event.email(),
            "password", event.rawPassword(),
            "role", role,
            "year", String.valueOf(Year.now().getValue()));

    String html = template;
    for (Map.Entry<String, String> e : values.entrySet()) {
      html = html.replace("{{" + e.getKey() + "}}", HtmlUtils.htmlEscape(e.getValue(), "UTF-8"));
    }
    return new MailContent(event.email(), SUBJECT, html, plainText(event, name, role));
  }

  private static String plainText(AccountCreatedEvent event, String name, String role) {
    return """
        Xin chào %s,

        Quản trị viên đã tạo cho bạn một tài khoản trên CostMatch Accounting.

        Email đăng nhập: %s
        Mật khẩu: %s
        Vai trò: %s

        Vì lý do bảo mật, không chuyển tiếp email này và không chia sẻ mật khẩu với người khác.
        """
        .formatted(name, event.email(), event.rawPassword(), role);
  }

  private static String displayNameOf(AccountCreatedEvent event) {
    String name = event.displayName();
    return name == null || name.isBlank() ? event.email() : name.strip();
  }

  private static String roleLabelOf(AccountCreatedEvent event) {
    return event.isAdmin() ? "Quản trị viên" : "Kế toán viên";
  }

  private static String loadTemplate() {
    try (InputStream in = AccountCreatedMailComposer.class.getResourceAsStream(TEMPLATE_PATH)) {
      if (in == null) {
        throw new IllegalStateException("Thiếu template email " + TEMPLATE_PATH);
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException("Không đọc được template email " + TEMPLATE_PATH, e);
    }
  }
}
