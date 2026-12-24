package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.OptionalExternalLinkFormat;
import com.ticketon.api.event.SessionTimeFields;
import com.ticketon.api.event.SessionTimeOrder;
import com.ticketon.api.event.WholeMinute;
import com.ticketon.api.validation.FilledText;
import com.ticketon.application.eventchange.port.in.RequestVenueChangeCommand;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.event.Venue;
import com.ticketon.domain.eventchange.ChangeReason;
import com.ticketon.domain.eventchange.SessionMove.DateAndTime;
import com.ticketon.domain.organizer.ExternalLink;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** 장소 변경 신청 — 일시도 함께 바뀌면 한 번에 보낸다. */
@Schema(description = "장소 변경 신청")
public record RequestVenueChangeRequest(
        @Schema(description = "새 공연장 이름", example = "소극장 물결", requiredMode = REQUIRED)
        @FilledText(message = "새 장소를 입력해 주세요.")
        String venueName,

        @Schema(description = "새 주소", example = "서울특별시 종로구 대학로 12", requiredMode = REQUIRED)
        @FilledText(message = "주소를 입력해 주세요.")
        String venueAddress,

        @Schema(description = "새 장소의 상세 안내 (선택). 비우면 옛 안내를 지운다", example = "지하 1층", requiredMode = NOT_REQUIRED, nullable = true)
        String venueDetails,

        @Schema(description = "새 장소의 지도 링크 (선택). 비우면 옛 링크를 지운다", example = "https://map.example/place/12", requiredMode = NOT_REQUIRED,
                nullable = true)
        @OptionalExternalLinkFormat
        String mapLink,

        @Schema(description = "일시도 함께 바꾸는 회차 (선택)", requiredMode = NOT_REQUIRED, nullable = true)
        @Valid
        List<@NotNull MovedSession> sessions,

        @Schema(description = "좌석 배치도 다른지 (선택). 참이면 고치던 새 배치도를 함께 신청한다", requiredMode = NOT_REQUIRED, nullable = true)
        Boolean newFloorPlan,

        @Schema(description = "조정한 자리 (선택). 넣지 않은 티켓은 재배정 안대로 앉힌다", requiredMode = NOT_REQUIRED, nullable = true)
        @Valid
        List<@NotNull ChosenSeat> seats,

        @Schema(description = "사유 — 승인되면 예매자에게 그대로 전달된다. 200자까지", example = "출연 배우의 부상으로 공연을 한 주 미룹니다.", requiredMode = REQUIRED)
        @FilledText(message = "사유를 입력해 주세요.")
        @ChangeReasonRule
        String reason) {

    @Schema(hidden = true)
    @AssertTrue(message = "같은 회차를 두 번 보냈습니다.")
    boolean isEachSessionOnce() {
        return sessions == null || sessions.stream().filter(Objects::nonNull).map(MovedSession::sessionId).distinct().count()
                == sessions.stream().filter(Objects::nonNull).count();
    }

    @Schema(hidden = true)
    @AssertTrue(message = "같은 티켓을 두 번 보냈습니다.")
    boolean isEachTicketOnce() {
        return seats == null || seats.stream().filter(Objects::nonNull).map(ChosenSeat::ticketId).distinct().count()
                == seats.stream().filter(Objects::nonNull).count();
    }

    RequestVenueChangeCommand toCommand(ActingStaff actingStaff, long eventId) {
        return new RequestVenueChangeCommand(actingStaff, eventId, new Venue(venueName, venueAddress), venueDetails,
                mapLink == null || mapLink.isBlank() ? null : ExternalLink.of(mapLink),
                sessions == null ? Map.of() : sessions.stream().collect(Collectors.toMap(MovedSession::sessionId, MovedSession::time)),
                Boolean.TRUE.equals(newFloorPlan),
                seats == null ? Map.of() : seats.stream().collect(Collectors.toMap(ChosenSeat::ticketId, ChosenSeat::seatId)),
                new ChangeReason(reason));
    }

    /** 조정한 자리. */
    @Schema(description = "조정한 자리")
    public record ChosenSeat(
            @Schema(description = "티켓 id", example = "301", requiredMode = REQUIRED)
            long ticketId,
            @Schema(description = "새 배치도의 좌석 id", example = "9001", requiredMode = REQUIRED)
            long seatId) {
    }

    /** 일시도 바꾸는 회차. */
    @Schema(description = "일시도 바꾸는 회차")
    @SessionTimeOrder
    public record MovedSession(
            @Schema(description = "회차 id", example = "12", requiredMode = REQUIRED)
            long sessionId,

            @Schema(description = "새 날짜 — 한국 날짜", example = "2027-05-15", requiredMode = REQUIRED)
            @NotNull(message = "새 날짜를 입력해 주세요.")
            LocalDate date,

            @Schema(description = "새 시작 시각 — 회차형은 필수, 종일형은 비운다", example = "19:00", type = "string", pattern = "^([01][0-9]|2[0-3]):[0-5][0-9](:00)?$",
                    requiredMode = NOT_REQUIRED, nullable = true)
            @WholeMinute
            LocalTime startTime,

            @Schema(description = "새 종료 시각 — 선택. 시작보다 늦게", example = "21:00", type = "string", pattern = "^([01][0-9]|2[0-3]):[0-5][0-9](:00)?$",
                    requiredMode = NOT_REQUIRED, nullable = true)
            @WholeMinute
            LocalTime endTime) implements SessionTimeFields {

        private DateAndTime time() {
            return new DateAndTime(date, startTime, startTime == null ? null : endTime);
        }
    }
}
