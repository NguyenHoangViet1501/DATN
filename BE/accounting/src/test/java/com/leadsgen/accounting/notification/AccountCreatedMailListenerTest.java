package com.leadsgen.accounting.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.leadsgen.accounting.auth.AccountCreatedEvent;
import com.leadsgen.accounting.auth.domain.RoleCode;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AccountCreatedMailListenerTest {

  private final MailDeliveryService delivery = mock(MailDeliveryService.class);
  private final AccountCreatedEvent event =
      new AccountCreatedEvent("a@x.com", "Anh A", "Matkhau@1", Set.of(RoleCode.USER));

  @Test
  void tatGuiMail_thiKhongGui() {
    var listener =
        new AccountCreatedMailListener(
            delivery, new MailProperties(false, "no-reply@x.com", null));

    listener.onAccountCreated(event);

    verify(delivery, never()).send(any());
  }

  @Test
  void batGuiMail_thiGuiToiEmailVuaTao() {
    var listener =
        new AccountCreatedMailListener(
            delivery, new MailProperties(true, "no-reply@x.com", "CostMatch"));

    listener.onAccountCreated(event);

    ArgumentCaptor<MailContent> captor = ArgumentCaptor.forClass(MailContent.class);
    verify(delivery).send(captor.capture());
    assertThat(captor.getValue().to()).isEqualTo("a@x.com");
  }
}
