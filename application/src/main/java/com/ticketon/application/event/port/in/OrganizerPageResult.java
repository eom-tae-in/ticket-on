package com.ticketon.application.event.port.in;

import com.ticketon.domain.organizer.StaffRole;
import java.time.LocalDate;
import java.util.List;

/**
 * 주최자 페이지.
 *
 * @param introduction 소개. 없으면 null
 * @param logoUrl      로고. 없으면 null이고 첫 글자와 색을 보인다
 * @param closed       닫힌 주최자인지. 운영진은 비어 있다
 * @param staff        지금 운영진. 소유자가 먼저다
 */
public record OrganizerPageResult(long organizerId, String name, String introduction, List<String> snsLinks, String logoUrl, String initial,
        int paletteIndex, boolean closed, List<Staff> staff, List<PageEvent> ongoingEvents, List<PageEvent> pastEvents) {

    public OrganizerPageResult {
        snsLinks = List.copyOf(snsLinks);
        staff = List.copyOf(staff);
        ongoingEvents = List.copyOf(ongoingEvents);
        pastEvents = List.copyOf(pastEvents);
    }

    public record Staff(long staffAccountId, String nickname, StaffRole role) {
    }

    /** @param posterUrl 없으면 null */
    public record PageEvent(String publicAddress, String title, String posterUrl, LocalDate firstDate, LocalDate lastDate, String venueName) {
    }
}
