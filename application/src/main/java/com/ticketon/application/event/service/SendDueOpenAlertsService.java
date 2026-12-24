package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.SendDueOpenAlertsUseCase;
import com.ticketon.application.event.port.out.OpenAlertRepository;
import com.ticketon.application.event.query.OpenAlertKey;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 알릴 신청을 모아 하나씩 보낸다. 실패한 신청은 남겨 두어 다음 작업이 다시 보낸다. */
@Service
public class SendDueOpenAlertsService implements SendDueOpenAlertsUseCase {

    private final OpenAlertRepository openAlertRepository;
    private final OpenAlertSender sender;
    private final Clock clock;

    SendDueOpenAlertsService(OpenAlertRepository openAlertRepository, OpenAlertSender sender, Clock clock) {
        this.openAlertRepository = openAlertRepository;
        this.sender = sender;
        this.clock = clock;
    }

    @Override
    public int sendDue() {
        int sent = 0;
        List<RuntimeException> failures = new ArrayList<>();
        for (OpenAlertKey key : openAlertRepository.findDue()) {
            try {
                if (sender.send(key, clock.instant())) {
                    sent++;
                }
            } catch (RuntimeException failure) {
                failures.add(failure);
            }
        }
        if (!failures.isEmpty()) {
            IllegalStateException failure = new IllegalStateException("오픈 알림 %d건을 보내지 못했습니다(보낸 것 %d건)".formatted(failures.size(), sent),
                    failures.getFirst());
            failures.stream().skip(1).forEach(failure::addSuppressed);
            throw failure;
        }
        return sent;
    }
}
