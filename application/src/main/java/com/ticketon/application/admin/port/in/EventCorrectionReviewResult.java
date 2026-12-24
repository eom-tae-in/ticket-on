package com.ticketon.application.admin.port.in;

import com.ticketon.domain.event.EventCorrectionRequest;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 수정 완료 확인 화면.
 *
 * @param overdue 기한이 지났는데 아직 고치지 않았는지
 * @param changes 요청한 뒤 고친 곳의 앞뒤 — 출연이면 바뀐 회차마다 하나다. 바뀐 것이 없으면 비어 있다
 */
public record EventCorrectionReviewResult(EventCorrectionRequest request, String eventTitle, String publicAddress, long organizerId,
        String organizerName, boolean overdue, boolean pageTakenDown, List<Change> changes) {

    /**
     * 요청할 때와 지금의 내용. 포스터는 그림 주소다. 비어 있는 칸이면 null이다.
     *
     * @param sessionDate 출연이 아니면 null
     * @param startTime   출연이 아니거나 종일형이면 null
     */
    public record Change(LocalDate sessionDate, LocalTime startTime, String before, String after) {
    }
}
