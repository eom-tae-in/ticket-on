package com.ticketon.application.notification.service;

import com.ticketon.application.notification.port.in.PurgeExpiredNotificationsResult;
import com.ticketon.application.notification.port.in.PurgeExpiredNotificationsUseCase;
import com.ticketon.application.notification.port.out.NotificationInboxRepository;
import com.ticketon.application.notification.port.out.NotificationSendRecordRepository;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.notification.InboxNotification;
import com.ticketon.domain.notification.NotificationSendRecord;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 보관 기간이 지난 알림함과 발송 이력 지우기 — 며칠까지 보관하는지는 도메인({@link InboxNotification}, {@link NotificationSendRecord})이 정한다. */
@Service
public class PurgeExpiredNotificationsService implements PurgeExpiredNotificationsUseCase {

    private final NotificationInboxRepository inboxRepository;
    private final NotificationSendRecordRepository sendRecordRepository;
    private final Clock clock;

    public PurgeExpiredNotificationsService(NotificationInboxRepository inboxRepository,
            NotificationSendRecordRepository sendRecordRepository, Clock clock) {
        this.inboxRepository = inboxRepository;
        this.sendRecordRepository = sendRecordRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public PurgeExpiredNotificationsResult purgeExpiredNotifications() {
        LocalDate today = KoreanTime.toDate(clock.instant());
        return new PurgeExpiredNotificationsResult(inboxRepository.deleteSentBefore(InboxNotification.retainedFrom(today)),
                sendRecordRepository.deleteSentBefore(NotificationSendRecord.retainedFrom(today)));
    }
}
