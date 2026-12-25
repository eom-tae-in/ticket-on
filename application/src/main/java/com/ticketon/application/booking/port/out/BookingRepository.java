package com.ticketon.application.booking.port.out;

import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingNumber;
import com.ticketon.domain.booking.TicketReplacement;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 예매 건 저장소 — 나가는 포트. 지우는 메서드가 없다 — 실패한 예매 건도 남는다(docs/06 "결제").
 * <p>
 * <b>잠금 — 선점 줄 다음이다.</b> 예매 건을 고치는 흐름은 그 선점 줄을 먼저 잠근다({@link SeatHoldRepository}).
 */
public interface BookingRepository {

    /**
     * 새 예매 건을 저장한다.
     *
     * @return id가 붙은 예매 건
     * @throws IllegalArgumentException 이미 저장된 예매 건이면
     */
    Booking add(Booking newBooking);

    /** 결제 상태와 실패한 까닭, 승인 요청, 결제한 시각을 지금 값으로 쓴다. 산 것과 금액은 바뀌지 않는다. */
    void update(Booking booking);

    /** 그 선점의 끝나지 않은 예매 건(결제 대기 · 확인 필요)을 잠그고 읽는다. 많아야 하나다. */
    Optional<Booking> findUnsettledByHoldForUpdate(long seatHoldId);

    /** 예매번호로 찾는다. 잠그지 않는다. */
    Optional<Booking> findByNumber(BookingNumber number);

    Optional<Booking> findById(long bookingId);

    /**
     * 예매 건마다 예매한 관객. 표를 산 사람을 셀 때처럼 여러 예매 건의 관객만 필요하면 예매 건을 하나씩 읽지 않고 이것으로 한 번에 읽는다.
     *
     * @return 예매 건 id → 관객 계정 id
     */
    Map<Long, Long> findAudienceAccountIds(Collection<Long> bookingIds);

    /** 그 관객이 결제를 마친 예매 건 — 최근에 예매한 차례. 변경의 새 결제는 바꾼 예매 건에 딸린 것이라 넣지 않는다. */
    List<Booking> findPaidByAudience(long audienceAccountId);

    /** 예매 건 줄을 잠그고 읽는다. 그 선점 줄을 먼저 잠갔어야 한다. */
    Optional<Booking> findByIdForUpdate(long bookingId);

    /** 그 시각까지 승인을 요청했는데 결과를 아직 모르는 예매 건 — 먼저 요청한 차례. 잠그지 않는다. */
    List<Booking> findUnconfirmedRequestedBy(Instant requestedBy);

    /** 그 관객이 그 행사에서 결제를 마친 예매 건 id — 티켓이 있는 예매 건이다. 먼저 예매한 차례. 변경의 새 결제는 넣지 않는다. */
    List<Long> findPaidIds(long eventId, long audienceAccountId);

    /**
     * 변경의 새 결제로 발급한 티켓을 남긴다 — 나중에 그 티켓을 환불할 결제를 찾는다.
     *
     * @param newTicketIds 바꿀 티켓({@link TicketReplacement#ticketIds})과 같은 순서
     */
    void recordChangeIssued(long changeBookingId, List<Long> newTicketIds);

    /**
     * 그 예매 건에서 변경으로 발급한 티켓마다 그 돈을 받은 결제.
     *
     * @return 티켓 id → 변경의 새 결제. 처음부터 산 티켓은 들어 있지 않다
     */
    Map<Long, Booking> findChangePaymentsByNewTicket(long changedBookingId);
}
