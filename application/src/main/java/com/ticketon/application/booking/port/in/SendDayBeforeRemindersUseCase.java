package com.ticketon.application.booking.port.in;

/** 내일 볼 표를 가진 관객에게 공연 전날 리마인더를 보낸다(docs/12 "전날 리마인더"). 매일 낮 12시에 도는 작업이 부른다. */
public interface SendDayBeforeRemindersUseCase {

    /** @return 알린 수. 관객과 회차마다 하나다 */
    int sendForTomorrow();
}
