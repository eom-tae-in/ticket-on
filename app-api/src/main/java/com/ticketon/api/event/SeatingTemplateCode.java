package com.ticketon.api.event;

import com.ticketon.domain.event.SeatingTemplate;

/**
 * 좌석 템플릿의 API 이름 — 화면 타입에 쓰인다(docs/02 "템플릿 우선"). 도메인 값을 바깥에 그대로 내보내지 않으려고 따로 둔다. 이름은 도메인
 * ({@link SeatingTemplate})과 같다.
 */
public enum SeatingTemplateCode {

    /** 소극장형 100석. */
    SMALL_THEATER(SeatingTemplate.SMALL_THEATER),

    /** 블랙박스형 150석. */
    BLACK_BOX(SeatingTemplate.BLACK_BOX),

    /** 강당형 300석. */
    AUDITORIUM(SeatingTemplate.AUDITORIUM),

    /** 대학 소공연장 500석. */
    CAMPUS_THEATER(SeatingTemplate.CAMPUS_THEATER),

    /** 빈 캔버스. */
    BLANK(SeatingTemplate.BLANK);

    private final SeatingTemplate template;

    SeatingTemplateCode(SeatingTemplate template) {
        this.template = template;
    }

    static SeatingTemplateCode from(SeatingTemplate template) {
        for (SeatingTemplateCode code : values()) {
            if (code.template == template) {
                return code;
            }
        }
        throw new IllegalArgumentException("API 이름이 없는 좌석 템플릿: " + template);
    }

    SeatingTemplate toSeatingTemplate() {
        return template;
    }
}
