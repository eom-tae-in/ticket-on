package com.ticketon.application.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.application.notification.port.in.PurgeExpiredNotificationsResult;
import com.ticketon.common.KoreanTime;
import com.ticketon.common.MutableClock;
import com.ticketon.domain.notification.InboxNotification;
import com.ticketon.domain.notification.NotificationChannel;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.notification.NotificationSendRecord;
import com.ticketon.domain.notification.SendResult;
import java.time.Instant;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("보관 기간이 지난 알림 기록 지우기 — 알림함 1년, 발송 이력 90일 (docs/11 \"데이터 보관\")")
class PurgeExpiredNotificationsServiceTest {

    /** 한서윤이 저녁에 예매 완료 알림을 받은 때. */
    private static final Instant RECEIVED_AT = KoreanTime.toInstant(LocalDateTime.of(2026, 10, 15, 21, 0));

    private final FakeNotificationInboxRepository inboxRepository = new FakeNotificationInboxRepository();
    private final RecordingNotificationSendRecordRepository sendRecordRepository = new RecordingNotificationSendRecordRepository();
    private final MutableClock clock = MutableClock.at(LocalDateTime.of(2026, 10, 15, 21, 0));
    private final PurgeExpiredNotificationsService service = new PurgeExpiredNotificationsService(inboxRepository, sendRecordRepository,
            clock);

    @Test
    @DisplayName("10/15에 받은 알림은 다음 해 10/15까지 알림함에 있고 10/16에 지워진다")
    void inboxKeptForAYear() {
        inboxRepository.add(InboxNotification.keptFor(NotificationRecipient.audience(1), NotificationKind.BOOKING_COMPLETED,
                new NotificationContent("예매가 완료되었습니다", "티켓 링크"), RECEIVED_AT).orElseThrow());

        clock.moveTo(KoreanTime.toInstant(LocalDateTime.of(2027, 10, 15, 4, 0)));
        assertThat(service.purgeExpiredNotifications()).isEqualTo(new PurgeExpiredNotificationsResult(0, 0));

        clock.moveTo(KoreanTime.toInstant(LocalDateTime.of(2027, 10, 16, 4, 0)));
        assertThat(service.purgeExpiredNotifications()).isEqualTo(new PurgeExpiredNotificationsResult(1, 0));
        assertThat(inboxRepository.all()).isEmpty();
    }

    @Test
    @DisplayName("발송 이력은 90일째(2027-01-13)까지 있고 다음 날 지워진다")
    void sendRecordKeptForNinetyDays() {
        sendRecordRepository.add(new NotificationSendRecord(NotificationKind.BOOKING_COMPLETED, NotificationChannel.EMAIL,
                "seoyun@example.com", SendResult.success(), RECEIVED_AT));

        clock.moveTo(KoreanTime.toInstant(LocalDateTime.of(2027, 1, 13, 4, 0)));
        assertThat(service.purgeExpiredNotifications().sendRecordCount()).isZero();

        clock.moveTo(KoreanTime.toInstant(LocalDateTime.of(2027, 1, 14, 4, 0)));
        assertThat(service.purgeExpiredNotifications().sendRecordCount()).isEqualTo(1);
        assertThat(sendRecordRepository.records()).isEmpty();
    }
}
