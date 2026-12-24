package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.eventchange.port.in.DelayImpactResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

/** 공연 지연 처리 화면({@link DelayImpactResult}). */
@Schema(description = "공연 지연 처리 화면")
public record DelayImpactResponse(
        @Schema(description = "회차 날짜", example = "2027-03-19", requiredMode = REQUIRED)
        LocalDate date,
        @Schema(description = "회차 시작 시각. 종일형이면 없다", example = "19:30", type = "string", requiredMode = NOT_REQUIRED, nullable = true)
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
        LocalTime startTime,
        @Schema(description = "예정 시작 시각", example = "2027-03-19T19:30:00+09:00", requiredMode = REQUIRED)
        OffsetDateTime startsAt,
        @Schema(description = "이때부터 시작했으면 처리한다 — 예정보다 30분 뒤", example = "2027-03-19T20:00:00+09:00", requiredMode = REQUIRED)
        OffsetDateTime refundableFrom,
        @Schema(description = "처리할 수 있는 마지막 때. 종료 시각이 없는 회차가 있어 아직 모르면 없다", requiredMode = NOT_REQUIRED, nullable = true)
        OffsetDateTime closesAt,
        @Schema(description = "그 회차에 입장한 예매 티켓 장수 — 환급 대상", example = "88", requiredMode = REQUIRED)
        int tickets,
        @Schema(description = "입장하지 않아 대상이 아닌 예매 티켓 장수", example = "1", requiredMode = REQUIRED)
        int absentTickets,
        @ArraySchema(arraySchema = @Schema(description = "구역과 금액이 같은 티켓끼리 묶은 환급", requiredMode = REQUIRED))
        List<RefundLineResponse> refundLines,
        @Schema(description = "환급 합계(원)", example = "316000", requiredMode = REQUIRED)
        long refundAmount) {

    static DelayImpactResponse from(DelayImpactResult result) {
        return new DelayImpactResponse(result.date(), result.startTime(), korean(result.startsAt()), korean(result.refundableFrom()),
                result.closesAt() == null ? null : korean(result.closesAt()), result.tickets(), result.absentTickets(),
                result.refundLines().stream().map(RefundLineResponse::from).toList(), result.refundAmount());
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }
}
