package com.ticketon.api.checkin;

import com.ticketon.application.checkin.port.in.CheckinDevice;
import com.ticketon.application.checkin.port.in.CheckinDevice.StaffEvent;
import com.ticketon.domain.account.AccountRef;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * 이 기기가 고른 행사(운영진)와 입구 — 로그인 세션에 둔다. 같은 검표 계정의 다른 태블릿은 세션이 달라 서로 영향이 없다. 세션은 DB에 직렬화돼 저장되므로 숫자만
 * 담는다.
 */
final class CheckinDeviceSession {

    private static final String ORGANIZER = "ticketon.checkin.organizer";
    private static final String EVENT = "ticketon.checkin.event";
    private static final String ENTRANCE = "ticketon.checkin.entrance";

    private CheckinDeviceSession() {
    }

    static CheckinDevice of(AccountRef account, HttpServletRequest request) {
        HttpSession session = request.getSession();
        Long organizerId = (Long) session.getAttribute(ORGANIZER);
        Long eventId = (Long) session.getAttribute(EVENT);
        return new CheckinDevice(account, eventId == null ? null : new StaffEvent(organizerId, eventId), (Long) session.getAttribute(ENTRANCE));
    }

    /** 다른 행사를 고르면 입구도 다시 고른다. */
    static void chooseEvent(HttpServletRequest request, StaffEvent chosen) {
        HttpSession session = request.getSession();
        if (!Long.valueOf(chosen.eventId()).equals(session.getAttribute(EVENT))) {
            session.removeAttribute(ENTRANCE);
        }
        session.setAttribute(ORGANIZER, chosen.organizerId());
        session.setAttribute(EVENT, chosen.eventId());
    }

    static void chooseEntrance(HttpServletRequest request, long entranceId) {
        request.getSession().setAttribute(ENTRANCE, entranceId);
    }

    /** 새로 로그인한 기기는 입구부터 고른다. */
    static void forget(HttpServletRequest request) {
        HttpSession session = request.getSession();
        session.removeAttribute(ORGANIZER);
        session.removeAttribute(EVENT);
        session.removeAttribute(ENTRANCE);
    }
}
