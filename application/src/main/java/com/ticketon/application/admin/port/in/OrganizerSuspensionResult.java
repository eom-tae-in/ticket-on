package com.ticketon.application.admin.port.in;

import com.ticketon.application.admin.query.OrganizerEventToSuspend;
import com.ticketon.domain.organizer.OrganizerSuspension;
import java.util.List;

/**
 * 주최자의 정지 화면.
 *
 * @param history   지금까지의 정지 — 최근 것부터. 걸려 있는 정지는 끝난 시각이 없다
 * @param events    고를 수 있는 행사
 * @param operators 영구 정지할 때 함께 차단할 수 있는 운영자
 */
public record OrganizerSuspensionResult(long organizerId, String organizerName, List<OrganizerSuspension> history, List<Event> events,
        List<Operator> operators) {

    /**
     * @param bookers    남은 회차의 표를 가진 사람 수
     * @param allBookers 지난 회차까지 센 사람 수
     */
    public record Event(OrganizerEventToSuspend event, int bookers, int allBookers) {
    }

    public record Operator(long staffAccountId, String nickname, String email) {
    }
}
