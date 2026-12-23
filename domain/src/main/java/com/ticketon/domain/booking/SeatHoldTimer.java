package com.ticketon.domain.booking;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.policy.TimePolicy;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * 선점 타이머 — 좌석 선택 ~ 동의 10분, 결제 7분의 두 타이머가 차례로 돈다(docs/06 "타이머 두 개"). 마감 시각 하나로 센다.
 * <table>
 *   <caption>타이머가 바뀌는 때</caption>
 *   <tr><th>때</th><th>단계</th><th>마감</th></tr>
 *   <tr><td>좌석(매수) 선택 화면 진입({@link #start})</td><td>좌석 선택</td><td>지금 + 10분</td></tr>
 *   <tr><td>결제창을 엶({@link #openPayment})</td><td>결제</td><td>지금 + 7분. 열기 직전 남은 10분 타이머 시간을 기억한다</td></tr>
 *   <tr><td>결제 실패 — 한도 초과 · 인증 실패({@link #failPayment})</td><td>좌석 선택</td><td>지금 + 기억한 시간(남은 시간 복원)</td></tr>
 *   <tr><td>관객이 결제창을 닫음</td><td>그대로</td><td>그대로(유지)</td></tr>
 * </table>
 * <ul>
 *   <li><b>회차 선택 단계에서는 돌지 않는다</b> — 아직 아무것도 잠그지 않는다. 8회차 공연에서 날짜를 고민하다 3분을 써도 좌석 고를 시간은 10분
 *       그대로다. 그래서 타이머는 선점과 함께 좌석(매수) 선택 화면에 들어가는 순간 시작한다. 수량형 · 묶음권도 같은 10분 하나다.</li>
 *   <li><b>쿠폰 입력 · 정보 확인 · 동의는 10분 안에서</b> 한다. 7분은 앱 전환 · 카드 인증처럼 결제창 안에서 생기는 지연을 위한 것이다.</li>
 *   <li><b>결제 실패는 포기가 아니다</b> — 좌석을 유지하고 남은 시간을 복원해 다른 카드로 다시 시도할 수 있다(docs/06 "실패 · 중단 · 이탈을
 *       구분합니다"). 3분 남기고 결제창을 열었다가 실패하면 다시 3분이다.</li>
 *   <li><b>결제창을 닫으면 유지</b> — 좌석도 타이머도 그대로 두고 이전 화면으로 돌아간다. 타이머를 바꾸는 일이 없어 메서드가 없다.</li>
 *   <li><b>마감 시각이 되면 만료</b>({@link #isExpiredAt}) — 결제창을 열고 6분 59초는 유효하고 7분이면 만료다. 만료는 선점의 일이다(docs/14
 *       "선점").</li>
 * </ul>
 * docs/99 E "좌석 선점" — <b>결제창을 닫았다가 다시 열면 7분을 새로 시작하지 않는다.</b> 남은 결제 시간 그대로다. docs/06은 "결제창을 여는 순간 다시
 * 시작"이라 하지만, 열고 닫기를 되풀이하면 비용 없이 좌석을 끝없이 붙잡을 수 있다 — 반복 선점을 따로 막지 않는 까닭이 "타이머는 화면에 들어오는
 * 순간부터 돈다"였다(docs/06 "선점 반복 악용"). 결제에 실패해 좌석 선택 단계로 돌아온 뒤 다시 열면 7분이 새로 시작한다.
 * <p>
 * 값이 바뀌지 않는다 — 바꾸는 메서드는 새 타이머를 돌려준다. 저장소에서 다시 읽을 때는 생성자를 쓴다. 현재 시각은 인자로 받는다.
 *
 * @param stage                          지금 세는 단계
 * @param expiresAt                      마감 시각 — 이 순간부터 만료다
 * @param selectionTimeLeftAtPaymentOpen 결제 단계일 때만 — 결제창을 열기 직전 남아 있던 좌석 선택 타이머 시간. 결제에 실패하면 이만큼 복원한다
 */
public record SeatHoldTimer(SeatHoldTimerStage stage, Instant expiresAt, Optional<Duration> selectionTimeLeftAtPaymentOpen) {

    public SeatHoldTimer {
        Objects.requireNonNull(stage, "stage");
        Objects.requireNonNull(expiresAt, "expiresAt");
        Objects.requireNonNull(selectionTimeLeftAtPaymentOpen, "selectionTimeLeftAtPaymentOpen");
        boolean inPayment = stage == SeatHoldTimerStage.PAYMENT;
        if (inPayment != selectionTimeLeftAtPaymentOpen.isPresent()) {
            throw new IllegalArgumentException("결제 단계만 결제창을 열기 직전 남은 시간을 갖습니다: " + stage + ", " + selectionTimeLeftAtPaymentOpen);
        }
        if (inPayment && !selectionTimeLeftAtPaymentOpen.get().isPositive()) {
            throw new IllegalArgumentException("결제창을 열기 직전 남은 시간은 0보다 커야 합니다: " + selectionTimeLeftAtPaymentOpen.get());
        }
    }

    /** 좌석(매수) 선택 화면에 들어온 순간 — 좌석 선택 타이머 10분이 시작한다. */
    public static SeatHoldTimer start(Instant now) {
        Objects.requireNonNull(now, "now");
        return new SeatHoldTimer(SeatHoldTimerStage.SEAT_SELECTION, now.plus(TimePolicy.SEAT_SELECTION_TIMER), Optional.empty());
    }

    /** 그 순간 만료됐는지 — 마감 시각과 같거나 지났다. */
    public boolean isExpiredAt(Instant now) {
        Objects.requireNonNull(now, "now");
        return !now.isBefore(expiresAt);
    }

    /** 그 순간 남은 시간 — 화면 상단에 계속 보인다(docs/06 "표시와 만료"). 만료됐으면 0이다. */
    public Duration timeLeftAt(Instant now) {
        if (isExpiredAt(now)) {
            return Duration.ZERO;
        }
        return Duration.between(now, expiresAt);
    }

    /**
     * 만료되지 않았어야 한다.
     *
     * @throws RuleViolationException 만료됐으면({@link BookingErrorCode#SEAT_HOLD_EXPIRED})
     */
    void requireRunningAt(Instant now) {
        if (isExpiredAt(now)) {
            throw new RuleViolationException(BookingErrorCode.SEAT_HOLD_EXPIRED, "마감 " + expiresAt + ", 지금 " + now);
        }
    }

    /**
     * 결제창을 연다 — 7분이 새로 시작하고, 열기 직전 남은 좌석 선택 타이머 시간을 기억한다. 이미 결제 단계면(결제창을 닫았다가 다시 열면) 그대로다
     * (위 docs/99 E).
     *
     * @throws RuleViolationException 만료됐으면({@link BookingErrorCode#SEAT_HOLD_EXPIRED})
     */
    SeatHoldTimer openPayment(Instant now) {
        requireRunningAt(now);
        if (stage == SeatHoldTimerStage.PAYMENT) {
            return this;
        }
        return new SeatHoldTimer(SeatHoldTimerStage.PAYMENT, now.plus(TimePolicy.PAYMENT_TIMER), Optional.of(timeLeftAt(now)));
    }

    /**
     * 결제에 실패했다 — 좌석 선택 단계로 돌아가 결제창을 열기 직전 남은 시간을 복원한다. 이미 좌석 선택 단계면(실패를 두 번 받으면) 그대로다.
     *
     * @throws RuleViolationException 만료됐으면({@link BookingErrorCode#SEAT_HOLD_EXPIRED}) — 결제 타이머가 끝난 뒤의 실패는 복원하지 않는다
     */
    SeatHoldTimer failPayment(Instant now) {
        requireRunningAt(now);
        if (stage == SeatHoldTimerStage.SEAT_SELECTION) {
            return this;
        }
        return new SeatHoldTimer(SeatHoldTimerStage.SEAT_SELECTION, now.plus(selectionTimeLeftAtPaymentOpen.orElseThrow()), Optional.empty());
    }
}
