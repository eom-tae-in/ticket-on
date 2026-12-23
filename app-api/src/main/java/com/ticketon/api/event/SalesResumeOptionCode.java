package com.ticketon.api.event;

import com.ticketon.domain.event.SalesResumeOption;

/** [재개] 버튼 상태의 API 이름 — 도메인 값을 바깥에 그대로 내보내지 않으려고 따로 둔다. */
public enum SalesResumeOptionCode {

    /** 버튼을 보이지 않는다 — 판매 중단이 아니거나 판매가 끝났다. */
    NOT_PAUSED(SalesResumeOption.NOT_PAUSED),

    /** "관리자 조치로 중단됨"을 보이고 누를 수 없다. */
    HELD_BY_ADMIN(SalesResumeOption.HELD_BY_ADMIN),

    /** 누를 수 있다. */
    AVAILABLE(SalesResumeOption.AVAILABLE);

    private final SalesResumeOption option;

    SalesResumeOptionCode(SalesResumeOption option) {
        this.option = option;
    }

    static SalesResumeOptionCode from(SalesResumeOption option) {
        for (SalesResumeOptionCode code : values()) {
            if (code.option == option) {
                return code;
            }
        }
        throw new IllegalArgumentException("API 이름이 없는 재개 버튼 상태: " + option);
    }
}
