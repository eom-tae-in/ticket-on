package com.ticketon.application.event.service;

import com.ticketon.application.event.port.out.OpenAlertRepository;
import com.ticketon.application.event.query.DueOpenAlert;
import com.ticketon.application.event.query.OpenAlertKey;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.common.WebAddress;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 오픈 알림 신청 하나를 잠가 알리고 보낸 시각을 남긴다. 신청마다 트랜잭션이 하나라 한 명이 실패해도 나머지는 받는다. */
@Component
class OpenAlertSender {

    private final OpenAlertRepository openAlertRepository;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final WebAddress webAddress;

    OpenAlertSender(OpenAlertRepository openAlertRepository, SendNotificationUseCase sendNotificationUseCase, WebAddress webAddress) {
        this.openAlertRepository = openAlertRepository;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.webAddress = webAddress;
    }

    @Transactional
    public boolean send(OpenAlertKey key, Instant now) {
        Optional<DueOpenAlert> due = openAlertRepository.lockDue(key);
        if (due.isEmpty()) {
            return false;
        }
        sendNotificationUseCase.send(OpenAlertNotice.of(due.get(), webAddress));
        openAlertRepository.markSent(key, now);
        return true;
    }
}
