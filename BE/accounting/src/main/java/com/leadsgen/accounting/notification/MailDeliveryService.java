package com.leadsgen.accounting.notification;

import io.github.resilience4j.retry.annotation.Retry;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Gửi email qua SMTP. §1.12: retry có giới hạn (cấu hình {@code resilience4j.retry.instances
 * .accountMail}) rồi rơi vào fallback ghi log ERROR — không retry mãi, không nuốt lỗi im lặng.
 */
@Service
@RequiredArgsConstructor
public class MailDeliveryService {

  private static final Logger log = LoggerFactory.getLogger(MailDeliveryService.class);

  /** Logo nhúng inline ({@code <img src="cid:logo">}) — không phụ thuộc ảnh trên internet. */
  private static final ClassPathResource LOGO = new ClassPathResource("mail/logo.png");

  private final JavaMailSender mailSender;
  private final MailProperties properties;

  @Retry(name = "accountMail", fallbackMethod = "onSendFailed")
  public void send(MailContent mail) {
    mailSender.send(toMimeMessage(mail));
    log.info("Đã gửi email \"{}\" tới {}", mail.subject(), maskEmail(mail.to()));
  }

  /** Fallback của {@link Retry}: hết lượt thử → ghi ERROR để còn biết mà gửi lại bằng tay. */
  @SuppressWarnings("unused") // Resilience4j gọi qua reflection theo tên fallbackMethod.
  private void onSendFailed(MailContent mail, Exception e) {
    log.error("Gửi email \"{}\" tới {} thất bại", mail.subject(), maskEmail(mail.to()), e);
  }

  private MimeMessage toMimeMessage(MailContent mail) {
    MimeMessage message = mailSender.createMimeMessage();
    try {
      // multipart: bản HTML + bản chữ thuần + logo inline.
      MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
      helper.setFrom(properties.from(), properties.fromName());
      helper.setTo(mail.to());
      helper.setSubject(mail.subject());
      helper.setText(mail.plainText(), mail.html());
      helper.addInline("logo", LOGO, "image/png");
    } catch (MessagingException | UnsupportedEncodingException e) {
      throw new MailPreparationException("Không dựng được email", e);
    }
    return message;
  }

  /** §1.18: không log PII đầy đủ. */
  static String maskEmail(String email) {
    int at = email.indexOf('@');
    if (at <= 2) {
      return "***" + email.substring(Math.max(at, 0));
    }
    return email.substring(0, 2) + "***" + email.substring(at);
  }
}
