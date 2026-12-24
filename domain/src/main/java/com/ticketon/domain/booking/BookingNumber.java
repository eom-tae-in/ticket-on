package com.ticketon.domain.booking;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 예매번호 — <b>추측할 수 없는 숫자</b>다(docs/07 "예매번호는 추측할 수 없어야 합니다"). 순차 번호면 번호에서 판매 수가 드러난다. 티켓 번호의
 * 앞부분이 되고, 결제 업체에는 주문 id로 넘긴다.
 * <p>
 * 화면에는 뒤 네 자리만 "...0091"로 보인다(docs/07 예매 카드).
 *
 * @param value 숫자 {@value #LENGTH}자리 — 서비스가 {@link com.ticketon.common.TokenGenerator#digits}로 뽑아 넘긴다
 */
public record BookingNumber(String value) {

    /** 뒤 네 자리만 보이면서도 맞춰 볼 수 없을 만큼 길고, 전화로 불러 줄 수 있을 만큼 짧다. */
    public static final int LENGTH = 12;

    private static final int SHOWN_LENGTH = 4;
    private static final Pattern FORMAT = Pattern.compile("[0-9]{" + LENGTH + "}");

    public BookingNumber {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("예매번호는 숫자 " + LENGTH + "자리입니다");
        }
    }

    /** 밖에서 받은 값이 예매번호가 될 수 있는지. */
    public static boolean isValid(String input) {
        return input != null && FORMAT.matcher(input).matches();
    }

    /** 화면과 알림에 보이는 꼴 — "...0091". */
    public String shown() {
        return "..." + value.substring(LENGTH - SHOWN_LENGTH);
    }

    @Override
    public String toString() {
        return value;
    }
}
