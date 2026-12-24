package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;

/** 장소 변경 신청(docs/04 "장소 변경") — 운영진 누구나. 장소는 행사에 하나라 남은 회차가 모두 옮겨 간다. */
public interface RequestVenueChangeUseCase {

    VenueChangeFormResult form(ActingStaff actingStaff, long eventId);

    /**
     * @return 신청 id
     * @throws com.ticketon.domain.error.RuleViolationException 승인이 필요 없으면(예매가 열리기 전이고 초대권이 없음), 새 장소가 지금과 같으면, 옮길 수 없는
     *                                                          회차가 있으면, 겹치는 신청이 이미 기다리면
     */
    long request(RequestVenueChangeCommand command);
}
