package com.ticketon.application.booking.port.in;

import com.ticketon.domain.pricing.DiscountKind;
import com.ticketon.domain.ticket.TicketDisplayStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 예매 내역.
 *
 * @param upcoming 다가오는 예매 — 최근에 예매한 차례
 * @param past     지난 예매 — 공연이 모두 끝났거나 전부 취소된 카드
 */
public record BookingHistoryResult(List<EventCard> upcoming, List<EventCard> past) {

    /**
     * 행사 하나의 예매 카드.
     *
     * @param publicAddress    행사 공개 주소
     * @param eventTitle       행사 이름
     * @param venueName        장소 이름
     * @param sessions         유효한 티켓이 가리키는 회차 — 날짜 순. 전부 취소됐으면 취소된 티켓의 회차
     * @param validTicketCount 유효한 티켓 수
     * @param bookings         예매 건 — 최근에 예매한 차례
     */
    public record EventCard(String publicAddress, String eventTitle, String venueName, List<TicketSessionResult> sessions, int validTicketCount,
            List<BookingLine> bookings) {
    }

    /**
     * 예매 건 하나.
     *
     * @param bookingId     예매 건 id
     * @param bookingNumber 보이는 예매번호 — "...0091"
     * @param bookedAt      예매한 시각
     * @param bundleName    묶음권 이름. 묶음권이 아니면 null
     * @param tickets       티켓 — 유효한 것이 위, 취소된 것이 아래
     * @param netPaidAmount 실 결제액(원)
     */
    public record BookingLine(long bookingId, String bookingNumber, Instant bookedAt, String bundleName, List<TicketLine> tickets,
            long netPaidAmount) {
    }

    /**
     * 티켓 한 줄.
     *
     * @param ticketId     티켓 id
     * @param label        표기 — "R석 4열 5번", "스탠딩A · 0091-2"
     * @param number       티켓 번호 — "0091-2"
     * @param price        산 가격(원)
     * @param discountKind 적용된 할인
     * @param status       상태
     * @param statusLabel  상태 문구 — "취소됨 · 좌석 변경"
     * @param showsQr      QR과 공유 버튼을 보일지
     * @param sessions     가리키는 회차
     * @param forfeitedDays    묶음권에서 관객이 포기한 날 — 날짜 순
     * @param forfeitableDates 묶음권에서 출연자가 바뀌어 지금 포기할 수 있는 날 — 날짜 순
     */
    public record TicketLine(long ticketId, String label, String number, long price, DiscountKind discountKind, TicketDisplayStatus status,
            String statusLabel, boolean showsQr, List<TicketSessionResult> sessions, List<ForfeitedDay> forfeitedDays,
            List<LocalDate> forfeitableDates) {
    }

    /**
     * 묶음권에서 포기한 하루 — "5/4 포기 · 29,833원 환불 + 배상 2,983원"(docs/07 "출연자가 바뀐 날을 포기하면").
     *
     * @param refundAmount 돌려받은 그날 몫(원)
     * @param compensation 배상액(원)
     */
    public record ForfeitedDay(LocalDate date, long refundAmount, long compensation) {
    }
}
