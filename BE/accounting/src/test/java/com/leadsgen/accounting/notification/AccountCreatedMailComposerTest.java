package com.leadsgen.accounting.notification;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadsgen.accounting.auth.AccountCreatedEvent;
import com.leadsgen.accounting.auth.domain.RoleCode;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AccountCreatedMailComposerTest {

  private final AccountCreatedMailComposer composer = new AccountCreatedMailComposer();

  @Test
  void compose_dienDuThongTinDangNhapVaoTemplateThat() {
    AccountCreatedEvent event =
        new AccountCreatedEvent("a@x.com", "Anh A", "Matkhau@1", Set.of(RoleCode.USER));

    MailContent mail = composer.compose(event);

    assertThat(mail.to()).isEqualTo("a@x.com");
    assertThat(mail.subject()).isEqualTo(AccountCreatedMailComposer.SUBJECT);
    assertThat(mail.html())
        .contains("Anh A", "a@x.com", "Matkhau@1", "Kế toán viên", "cid:logo")
        .doesNotContain("Đăng nhập ngay", "đổi mật khẩu")
        .doesNotContain("{{");
    assertThat(mail.plainText()).contains("a@x.com", "Matkhau@1");
    assertThat(mail.toString()).doesNotContain("Matkhau@1");
  }

  @Test
  void compose_admin_hienVaiTroQuanTriVien() {
    AccountCreatedEvent event =
        new AccountCreatedEvent("a@x.com", "A", "Matkhau@1", Set.of(RoleCode.USER, RoleCode.ADMIN));

    assertThat(composer.compose(event).html()).contains("Quản trị viên");
  }

  /** Tên hiển thị do người nhập — không được chèn HTML vào email. */
  @Test
  void compose_escapeGiaTriNguoiDungNhap() {
    AccountCreatedEvent event =
        new AccountCreatedEvent("a@x.com", "<b>Hack</b>", "P&ss<1>A", Set.of(RoleCode.USER));

    String html = new AccountCreatedMailComposer("{{displayName}}|{{password}}")
        .compose(event)
        .html();

    assertThat(html).isEqualTo("&lt;b&gt;Hack&lt;/b&gt;|P&amp;ss&lt;1&gt;A");
  }

  @Test
  void compose_khongCoTenHienThi_thiChaoBangEmail() {
    AccountCreatedEvent event =
        new AccountCreatedEvent("a@x.com", "  ", "Matkhau@1", Set.of(RoleCode.USER));

    String html = new AccountCreatedMailComposer("{{displayName}}").compose(event).html();

    assertThat(html).isEqualTo("a@x.com");
  }
}
