package com.ticketon.application.booking.port.in;

import com.ticketon.domain.pricing.DiscountKind;
import java.util.List;

/**
 * 묶음권 하루 포기 화면.
 *
 * @param ticketId       티켓 id
 * @param eventTitle     행사 이름
 * @param bundleName     묶음권 이름. 묶음권이 아니면 null
 * @param label          표기 — "스탠딩A · 0091-2"
 * @param sessions       티켓이 가리키는 회차 — 날짜 순
 * @param paidAmount     실제로 낸 돈(원)
 * @param discountKind   받은 할인
 * @param discountAmount 받은 할인 금액(원)
 * @param days           지금 포기할 수 있는 날 — 날짜 순. 없으면 비어 있다
 */
public record BundleDayForfeitFormResult(long ticketId, String eventTitle, String bundleName, String label, List<TicketSessionResult> sessions,
        long paidAmount, DiscountKind discountKind, long discountAmount, List<Day> days) {

    /**
     * 포기할 수 있는 날 하나.
     *
     * @param sessionId     그날의 회차 id
     * @param session       그날의 회차
     * @param changes       바뀐 내용 — 주최자가 알린 순서대로
     * @param dayPrice      산 때의 그날 가격(원)
     * @param dayPriceTotal 산 때의 날짜별 가격 합계(원)
     * @param refundAmount  돌려받을 그날 몫(원)
     * @param compensation  배상액(원)
     */
    public record Day(long sessionId, TicketSessionResult session, List<String> changes, long dayPrice, long dayPriceTotal, long refundAmount,
            long compensation) {
    }
}
