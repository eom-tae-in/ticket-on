package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.event.Venue;
import com.ticketon.domain.eventchange.ChangeReason;
import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import com.ticketon.domain.organizer.ExternalLink;
import java.util.Map;
import java.util.Objects;

/**
 * 장소 변경 신청의 입력.
 *
 * @param venueDetails 새 장소의 상세 안내. 없으면 null
 * @param mapLink      새 장소의 지도 링크. 없으면 null
 * @param newTimes     일시도 함께 바꾸는 회차와 새 일시. 없으면 빈 값
 */
public record RequestVenueChangeCommand(ActingStaff actingStaff, long eventId, Venue venue, String venueDetails, ExternalLink mapLink,
        Map<Long, DateAndTime> newTimes, ChangeReason reason) {

    public RequestVenueChangeCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(venue, "venue");
        newTimes = Map.copyOf(newTimes);
        Objects.requireNonNull(reason, "reason");
    }
}
