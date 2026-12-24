package com.ticketon.application.booking.port.in;

import java.util.List;

/**
 * 법정 보존 기간(행사가 끝난 날부터 5년)이 지난 예매에서 누가 샀는지를 지운다(docs/11 "법정 보존 기간이 지나면"). 금액 · 좌석 · 연령대와 판매 숫자는
 * 그대로다.
 */
public interface SeparateExpiredBookersUseCase {

    /** @return 이번에 연결을 끊은 행사 */
    List<Long> separateExpiredBookers();
}
