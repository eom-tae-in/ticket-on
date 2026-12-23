package com.ticketon.application.event.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.event.SeatingTemplate;
import java.util.Objects;

/**
 * 좌석 템플릿으로 시작하기 입력(docs/02 "템플릿 우선").
 *
 * @param actingStaff   고르는 운영진과 주최자
 * @param eventId       행사 id
 * @param template      고른 템플릿
 * @param replaceBlocks 지금 배치를 지우는 것을 확인했는지. 블록이 없으면 보지 않는다
 */
public record ApplySeatingTemplateCommand(ActingStaff actingStaff, long eventId, SeatingTemplate template, boolean replaceBlocks) {

    public ApplySeatingTemplateCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(template, "template");
    }
}
