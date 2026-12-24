package com.ticketon.domain.booking;

import com.ticketon.common.AgeCalculator;
import java.time.LocalDate;

/**
 * 예매한 사람의 연령대 — 주최자의 연령대 통계에 쓴다(docs/11 "통계 — 연령대"). <b>생년월일은 예매 건에 남기지 않고 구간만 남긴다.</b> 나이는 회차 날짜의
 * 만 나이고, 묶음권은 첫 날로 본다(연령 제한과 같은 기준).
 * <p>
 * 이 상수 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum BookerAgeGroup {

    /** 10대 — 가입은 만 14세부터라 이보다 어린 구간은 없다. */
    TEENS,
    TWENTIES,
    THIRTIES,
    FORTIES,
    FIFTIES_AND_OVER;

    private static final int DECADE = 10;

    public static BookerAgeGroup of(LocalDate birthDate, LocalDate sessionDate) {
        int decade = AgeCalculator.ageOn(birthDate, sessionDate) / DECADE;
        return values()[Math.clamp(decade - 1, 0, values().length - 1)];
    }
}
