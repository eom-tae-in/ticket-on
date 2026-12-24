package com.ticketon.domain.booking;

import java.util.Objects;

/**
 * 결제가 끝나지 않은 까닭.
 *
 * @param code    까닭 코드 — 결제 업체가 준 코드이거나 아래 상수
 * @param message 까닭 문구
 */
public record BookingPaymentFailure(String code, String message) {

    /** 관객이 결제를 다시 시작해 앞의 예매 건은 쓰지 않는다. */
    public static final BookingPaymentFailure RESTARTED = new BookingPaymentFailure("PAYMENT_RESTARTED", "결제를 다시 시작했습니다.");

    /** 결제창을 연 뒤 돌아오지 않아 시간이 끝났다. */
    public static final BookingPaymentFailure ABANDONED = new BookingPaymentFailure("PAYMENT_ABANDONED", "결제 시간이 끝났습니다.");

    /** 답이 없던 승인을 결제 업체에 물어보니 승인되지 않았다. */
    public static final BookingPaymentFailure NOT_APPROVED = new BookingPaymentFailure("PAYMENT_NOT_APPROVED", "결제가 승인되지 않았습니다.");

    /** 변경의 새 결제는 승인됐는데 바꾸지 못해 전액을 돌려줬다. 바꾸려던 티켓은 그대로다. */
    public static final BookingPaymentFailure CHANGE_REFUNDED = new BookingPaymentFailure("CHANGE_REFUNDED",
            "예매를 변경하지 못해 새로 결제한 금액을 전액 환불했습니다. 기존 티켓은 그대로입니다.");

    private static final int CODE_MAXIMUM_LENGTH = 100;
    private static final int MESSAGE_MAXIMUM_LENGTH = 500;

    /** 업체가 준 글은 길이를 믿지 않는다 — 저장할 수 있는 만큼만 남긴다. */
    public BookingPaymentFailure {
        code = shortened(Objects.requireNonNull(code, "code"), CODE_MAXIMUM_LENGTH);
        message = shortened(Objects.requireNonNull(message, "message"), MESSAGE_MAXIMUM_LENGTH);
    }

    private static String shortened(String text, int maximumLength) {
        return text.length() <= maximumLength ? text : text.substring(0, maximumLength);
    }
}
