package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingConsentItem;
import com.ticketon.domain.pricing.DiscountKind;
import java.util.List;

/**
 * 결제 화면에 보일 것.
 *
 * @param holdId            선점 id
 * @param secondsLeft       남은 시간(초)
 * @param tickets           고른 티켓 — 담은 차례
 * @param couponApplied     한 장이라도 쿠폰을 썼는지. 코드를 넣었는데 false면 조기예매가 더 싸다
 * @param couponDiscount    쿠폰으로 깎인 금액 합계(원)
 * @param totalPrice        결제할 금액(원)
 * @param bookerName        예매자 이름
 * @param bookerPhoneNumber 가린 휴대폰 번호 — "010-****-5678"
 * @param consents          받아야 하는 확인 — 보일 차례
 */
public record BookingFormResult(long holdId, long secondsLeft, List<PricedTicketResult> tickets, boolean couponApplied,
        long couponDiscount, long totalPrice, String bookerName, String bookerPhoneNumber, List<ConsentResult> consents) {

    /**
     * 티켓 한 장.
     *
     * @param zoneName     구역 이름
     * @param place        자리 표기 — "R석 4열 5번", 수량형은 구역 이름
     * @param regularPrice 정가(원)
     * @param discountKind 적용된 할인
     * @param price        낼 가격(원)
     */
    public record PricedTicketResult(String zoneName, String place, long regularPrice, DiscountKind discountKind, long price) {
    }

    /**
     * 받아야 하는 확인 하나.
     *
     * @param item 항목
     * @param text 체크박스 옆 문구
     */
    public record ConsentResult(BookingConsentItem item, String text) {
    }
}
