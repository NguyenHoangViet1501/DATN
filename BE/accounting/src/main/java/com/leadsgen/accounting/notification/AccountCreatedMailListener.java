package com.leadsgen.accounting.notification;

import com.leadsgen.accounting.auth.AccountCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Tài khoản mới tạo xong → gửi email thông tin đăng nhập tới chính email đó.
 *
 * <ul>
 *   <li>AFTER_COMMIT: tạo tài khoản rollback thì không gửi.
 *   <li>{@code @Async}: request tạo tài khoản không phải chờ SMTP (vài giây, có retry).
 *   <li>Gửi mail lỗi KHÔNG làm hỏng việc tạo tài khoản — quản trị viên vẫn có thể báo mật khẩu
 *       bằng kênh khác; lỗi được ghi log ERROR ở {@link MailDeliveryService}.
 * </ul>
 */
@Component
@EnableConfigurationProperties(MailProperties.class)
public class AccountCreatedMailListener {

  private static final Logger log = LoggerFactory.getLogger(AccountCreatedMailListener.class);

  private final MailDeliveryService deliveryService;
  private final MailProperties properties;
  private final AccountCreatedMailComposer composer;

  public AccountCreatedMailListener(MailDeliveryService deliveryService, MailProperties properties) {
    this.deliveryService = deliveryService;
    this.properties = properties;
    this.composer = new AccountCreatedMailComposer();
  }

  @Async("mailExecutor")
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void onAccountCreated(AccountCreatedEvent event) {
    if (!properties.enabled()) {
      log.info("Bỏ qua email tài khoản mới: app.mail.enabled=false");
      return;
    }
    deliveryService.send(composer.compose(event));
  }
}
