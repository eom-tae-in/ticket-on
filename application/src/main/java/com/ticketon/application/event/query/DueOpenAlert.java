package com.ticketon.application.event.query;

import java.time.LocalDate;

/**
 * 이제 알릴 오픈 알림 신청.
 *
 * @param firstDate 첫 관람일. 일정이 없으면 null
 */
public record DueOpenAlert(long eventId, long audienceAccountId, Cause cause, String title, String publicAddress, String venueName,
        LocalDate firstDate) {

    /** 알리는 까닭 */
    public enum Cause {
        /** 예매가 열렸다 */
        OPENED,
        /** 열리기 전에 행사가 취소됐다 */
        CANCELLED,
        /** 열리기 전에 행사가 삭제됐다 */
        DELETED
    }
}
