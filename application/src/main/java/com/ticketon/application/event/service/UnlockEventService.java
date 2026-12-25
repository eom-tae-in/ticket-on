package com.ticketon.application.event.service;

import com.ticketon.application.account.service.LoginAttemptGuard;
import com.ticketon.application.event.port.in.UnlockEventCommand;
import com.ticketon.application.event.port.in.UnlockEventUseCase;
import com.ticketon.application.event.port.out.EventPasswordHashPort;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.domain.account.LoginAttemptKey;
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
    private final LoginAttemptGuard attemptGuard;

    public UnlockEventService(EventRepository eventRepository, EventPasswordHashPort passwordHashPort, LoginAttemptGuard attemptGuard) {
        this.eventRepository = eventRepository;
        this.passwordHashPort = passwordHashPort;
        this.attemptGuard = attemptGuard;
    }

    @Override
    public Optional<EventViewingPass> unlock(UnlockEventCommand command) {
        Event event = eventRepository.findByPublicAddress(command.publicAddress())
                .filter(found -> found.status().hasStartedSales())
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소"));
        EventVisibilitySetting visibility = event.visibility();
        if (visibility.requiresPassword()) {
            LoginAttemptKey attempt = LoginAttemptKey.ofEventPassword(command.publicAddress().value(), command.clientAddress());
            begin(attempt);
            if (!passwordHashPort.matches(command.password(), visibility.passwordHash())) {
                throw new RuleViolationException(EventErrorCode.EVENT_PASSWORD_MISMATCH, "행사 " + event.id().orElseThrow());
            }
            attemptGuard.succeed(attempt);
        }
        return visibility.viewingPass();
    }

    /** 막혔다는 안내를 로그인이 아니라 암호의 것으로 바꿔 알린다. */
    private void begin(LoginAttemptKey attempt) {
        try {
            attemptGuard.begin(attempt);
        } catch (RuleViolationException blocked) {
            throw new RuleViolationException(EventErrorCode.EVENT_PASSWORD_TEMPORARILY_BLOCKED, blocked.getMessage());
        }
    }
}
