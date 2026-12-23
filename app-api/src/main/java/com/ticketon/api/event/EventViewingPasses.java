package com.ticketon.api.event;

import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.EventViewingPass;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.LinkedHashMap;

/**
 * 암호를 맞힌 행사들 — 관객의 세션에 둔다(docs/03 "공개 수준 3단계"). 로그인해도 세션의 내용이 이어져, 암호를 맞히고 [예매하기]를 눌러 로그인한 관객에게 암호를
 * 다시 묻지 않는다. 세션은 DB에 직렬화돼 저장되므로 글자만 담는다.
 */
public final class EventViewingPasses {

    private static final String ATTRIBUTE = "ticketon.event.viewing-passes";

    /** 한 세션에 간직할 행사 수. 넘치면 먼저 연 것부터 잊는다. */
    private static final int MAXIMUM = 20;

    private EventViewingPasses() {
    }

    /** 그 행사의 열람 허용. 없으면 null */
    public static EventViewingPass find(HttpServletRequest request, EventPublicAddress publicAddress) {
        HttpSession session = request.getSession(false);
        String pass = session == null ? null : read(session).get(publicAddress.value());
        return pass == null ? null : new EventViewingPass(pass);
    }

    static void add(HttpServletRequest request, EventPublicAddress publicAddress, EventViewingPass pass) {
        HttpSession session = request.getSession();
        LinkedHashMap<String, String> passes = new LinkedHashMap<>(read(session));
        passes.putLast(publicAddress.value(), pass.value());
        while (passes.size() > MAXIMUM) {
            passes.pollFirstEntry();
        }
        session.setAttribute(ATTRIBUTE, passes);
    }

    @SuppressWarnings("unchecked")
    private static LinkedHashMap<String, String> read(HttpSession session) {
        Object passes = session.getAttribute(ATTRIBUTE);
        return passes == null ? new LinkedHashMap<>() : (LinkedHashMap<String, String>) passes;
    }
}
