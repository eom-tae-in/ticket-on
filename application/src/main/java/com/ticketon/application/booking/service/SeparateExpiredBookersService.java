package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.SeparateExpiredBookersUseCase;
import com.ticketon.application.booking.port.out.BookerSeparationRepository;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.RecordRetentionPolicy;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 5년 지난 예매의 관객 연결 끊기. 한 행사가 실패해도 나머지는 계속하고, 끝에 알린다. */
@Service
public class SeparateExpiredBookersService implements SeparateExpiredBookersUseCase {

    private final BookerSeparationRepository separationRepository;
    private final ExpiredBookerSeparator separator;
    private final Clock clock;

    SeparateExpiredBookersService(BookerSeparationRepository separationRepository, ExpiredBookerSeparator separator, Clock clock) {
        this.separationRepository = separationRepository;
        this.separator = separator;
        this.clock = clock;
    }

    @Override
    public List<Long> separateExpiredBookers() {
        Instant now = clock.instant();
        LocalDate fiveYearsAgo = KoreanTime.toDate(now).minus(RecordRetentionPolicy.LEGAL_TRANSACTION_RECORD_RETENTION);
        List<Long> separated = new ArrayList<>();
        IllegalStateException failed = null;
        for (long eventId : separationRepository.findEventIdsWithLinkedBookers(fiveYearsAgo)) {
            try {
                if (separator.separateIfExpired(eventId, now)) {
                    separated.add(eventId);
                }
            } catch (RuntimeException failure) {
                if (failed == null) {
                    failed = new IllegalStateException("5년 지난 예매의 관객 연결을 끊지 못한 행사가 있습니다");
                }
                failed.addSuppressed(new IllegalStateException("행사 " + eventId, failure));
            }
        }
        if (failed != null) {
            throw failed;
        }
        return List.copyOf(separated);
    }
}
