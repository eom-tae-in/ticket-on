package com.ticketon.domain.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.ticketon.common.ServiceSender;
import com.ticketon.domain.account.EmailAddress;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("광고 메일")
class MarketingMailTest {

    @Test
    @DisplayName("제목은 (광고)로 한 번만 시작하고, 본문 끝에 보낸 곳과 수신 거부 주소가 붙는다")
    void carriesWhatTheLawRequires() {
        MarketingMail mail = new MarketingMail(" (광고) 3월에 새로 열린 공연 ", "봄 공연을 소개합니다.");

        EmailMessage email = mail.contentFor(ServiceSender.withContact("help@example.com"), "https://ticket-on.example/unsubscribe/key")
                .emailTo(EmailAddress.of("haneul@example.com"), NotificationKind.MARKETING_MAIL);

        assertThat(email.subject().value()).isEqualTo("(광고) 3월에 새로 열린 공연");
        assertThat(email.body()).contains("봄 공연을 소개합니다.", "ticket-on · help@example.com", "수신 거부: https://ticket-on.example/unsubscribe/key");
    }

    @Test
    @DisplayName("제목에 (광고)만 적을 수 없다")
    void titleIsRequired() {
        assertThatIllegalArgumentException().isThrownBy(() -> new MarketingMail("(광고) ", "본문"));
    }
}
