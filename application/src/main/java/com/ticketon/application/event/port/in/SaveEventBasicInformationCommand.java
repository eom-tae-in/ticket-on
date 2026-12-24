package com.ticketon.application.event.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.event.ChangeNoticeDecision;
import java.util.Objects;

/**
 * 위저드 1단계(기본 정보) 저장 입력 — 단계의 칸을 모두 보낸다.
 *
 * @param actingStaff      저장하는 운영진과 주최자
 * @param eventId          행사 id
 * @param basicInformation 1단계에 적은 기본 정보
 * @param changeNotice 예매자에게 알릴지 고른 답. 고르지 않았으면 null — 큰 변경이면 묻는다(docs/04 "예매자에게 알리기")
 */
public record SaveEventBasicInformationCommand(ActingStaff actingStaff, long eventId, EventBasicInformationItems basicInformation,
        ChangeNoticeDecision changeNotice) {

    public SaveEventBasicInformationCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(basicInformation, "basicInformation");
    }

    /** 알릴지 아직 고르지 않은 입력. */
    public SaveEventBasicInformationCommand(ActingStaff actingStaff, long eventId, EventBasicInformationItems basicInformation) {
        this(actingStaff, eventId, basicInformation, null);
    }
}
