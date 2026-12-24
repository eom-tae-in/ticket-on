package com.ticketon.api.inventory;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.inventory.port.in.StaffSeatsResult;
import com.ticketon.application.inventory.port.in.StaffSeatsResult.SessionStaffSeats;
import com.ticketon.application.inventory.port.in.StaffSeatsResult.ZoneStaffReservation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 회차별 관계자석.
 *
 * @param sessions 관계자석을 바꿀 수 있는 회차, 일정 순서
 */
@Schema(description = "회차별 관계자석")
public record StaffSeatsResponse(
        @ArraySchema(arraySchema = @Schema(description = "끝나지 않았고 취소되지 않은 회차, 일정 순서", requiredMode = REQUIRED))
        List<SessionStaffSeatsResponse> sessions) {

    static StaffSeatsResponse from(StaffSeatsResult result) {
        return new StaffSeatsResponse(result.sessions().stream().map(SessionStaffSeatsResponse::from).toList());
    }

    /**
     * 한 회차의 관계자석.
     *
     * @param sessionId            회차 id
     * @param date                 날짜
     * @param startTime            회차형의 시작 시각
     * @param excludedSeatIds      판매 제외한 좌석
     * @param invitedSeatIds       초대권이 걸린 좌석
     * @param notExcludableSeatIds 지금 판매 제외할 수 없는 좌석
     * @param quantityZones        수량형 구역마다의 관계자 확보
     */
    @Schema(description = "한 회차의 관계자석")
    public record SessionStaffSeatsResponse(
            @Schema(description = "회차 id", example = "101", requiredMode = REQUIRED)
            long sessionId,

            @Schema(description = "날짜", example = "2027-05-08", requiredMode = REQUIRED)
            LocalDate date,

            @Schema(description = "회차형의 시작 시각. 종일형은 null", example = "19:00", type = "string", requiredMode = NOT_REQUIRED, nullable = true)
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
            LocalTime startTime,

            @ArraySchema(arraySchema = @Schema(description = "판매 제외한 좌석 id — 초대권이 걸린 것도 든다", requiredMode = REQUIRED))
            List<Long> excludedSeatIds,

            @ArraySchema(arraySchema = @Schema(description = "초대권이 걸린 좌석 id", requiredMode = REQUIRED))
            List<Long> invitedSeatIds,

            @ArraySchema(arraySchema = @Schema(description = "팔렸거나 예매 중이거나 일반 좌석에 초대권이 걸려 지금 판매 제외할 수 없는 좌석 id",
                    requiredMode = REQUIRED))
            List<Long> notExcludableSeatIds,

            @ArraySchema(arraySchema = @Schema(description = "수량형 구역마다의 관계자 확보", requiredMode = REQUIRED))
            List<ZoneStaffReservationResponse> quantityZones) {

        static SessionStaffSeatsResponse from(SessionStaffSeats session) {
            return new SessionStaffSeatsResponse(session.sessionId(), session.date(), session.startTime(), session.excludedSeatIds(),
                    session.invitedSeatIds(), session.notExcludableSeatIds(),
                    session.quantityZones().stream().map(ZoneStaffReservationResponse::from).toList());
        }
    }

    /**
     * 수량형 구역 하나의 관계자 확보.
     *
     * @param zoneId             구역 id
     * @param staffReservedCount 관계자 확보 수
     * @param invitedCount       발권한 초대권 수
     * @param remaining          관객에게 팔 수 있는 남은 자리
     */
    @Schema(description = "수량형 구역 하나의 관계자 확보")
    public record ZoneStaffReservationResponse(
            @Schema(description = "구역 id", example = "31", requiredMode = REQUIRED)
            long zoneId,

            @Schema(description = "관계자 확보 수", example = "10", requiredMode = REQUIRED)
            int staffReservedCount,

            @Schema(description = "발권한 초대권 수 — 관계자 확보 수를 이보다 줄일 수 없다", example = "4", requiredMode = REQUIRED)
            int invitedCount,

            @Schema(description = "관객에게 팔 수 있는 남은 자리", example = "38", requiredMode = REQUIRED)
            int remaining) {

        static ZoneStaffReservationResponse from(ZoneStaffReservation zone) {
            return new ZoneStaffReservationResponse(zone.zoneId(), zone.staffReservedCount(), zone.invitedCount(), zone.remaining());
        }
    }
}
