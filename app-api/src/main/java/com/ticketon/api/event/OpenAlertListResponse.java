package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.event.port.in.OpenAlertsResult;
import com.ticketon.application.event.query.RequestedOpenAlert;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "오픈 알림을 신청한 행사")
public record OpenAlertListResponse(
        @Schema(description = "아직 열리지 않은 행사. 먼저 열리는 것부터", requiredMode = REQUIRED)
        List<OpenAlertEventResponse> events,

        @Schema(description = "알림 설정의 예매 오픈 알림이 켜져 있는지", requiredMode = REQUIRED)
        boolean receiving) {

    static OpenAlertListResponse from(OpenAlertsResult result) {
        return new OpenAlertListResponse(result.alerts().stream().map(OpenAlertEventResponse::from).toList(), result.receiving());
    }

    @Schema(description = "오픈 알림을 신청한 행사 하나")
    public record OpenAlertEventResponse(
            @Schema(description = "행사의 공개 주소", example = "k3x9m2p7qa", requiredMode = REQUIRED)
            String publicAddress,

            @Schema(description = "행사 제목", example = "여름의 끝", requiredMode = REQUIRED)
            String title,

            @Schema(description = "예매 오픈 시각(한국 시각)", example = "2026-03-01T10:00:00+09:00", requiredMode = NOT_REQUIRED)
            OffsetDateTime bookingOpensAt) {

        static OpenAlertEventResponse from(RequestedOpenAlert alert) {
            return new OpenAlertEventResponse(alert.publicAddress(), alert.title(),
                    alert.bookingOpensAt() == null ? null : alert.bookingOpensAt().atZone(KoreanTime.ZONE).toOffsetDateTime());
        }
    }
}
