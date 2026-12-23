package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.UnlockEventCommand;
import com.ticketon.application.event.port.in.UnlockEventUseCase;
import com.ticketon.application.event.port.out.EventPasswordHashPort;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventViewingPass;
import com.ticketon.domain.event.EventVisibilitySetting;
import java.util.Optional;
import org.springframework.stereotype.Service;

/** 암호 보호 행사 열기. 해시를 확인하는 동안 DB 연결을 쥐지 않게 트랜잭션을 열지 않는다. */
@Service
public class UnlockEventService implements UnlockEventUseCase {

    private final EventRepository eventRepository;
    private final EventPasswordHashPort passwordHashPort;

    public UnlockEventService(EventRepository eventRepository, EventPasswordHashPort passwordHashPort) {
        this.eventRepository = eventRepository;
        this.passwordHashPort = passwordHashPort;
    }

    @Override
    public Optional<EventViewingPass> unlock(UnlockEventCommand command) {
        Event event = eventRepository.findByPublicAddress(command.publicAddress())
                .filter(found -> found.status().hasStartedSales())
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소"));
        EventVisibilitySetting visibility = event.visibility();
        if (visibility.requiresPassword() && !passwordHashPort.matches(command.password(), visibility.passwordHash())) {
            throw new RuleViolationException(EventErrorCode.EVENT_PASSWORD_MISMATCH, "행사 " + event.id().orElseThrow());
        }
        return visibility.viewingPass();
    }
}
