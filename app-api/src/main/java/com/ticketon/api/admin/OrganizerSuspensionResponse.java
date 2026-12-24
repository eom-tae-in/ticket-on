package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.EventStatusCode;
import com.ticketon.application.admin.port.in.OrganizerSuspensionResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

/** 주최자의 정지 화면({@link OrganizerSuspensionResult}). */
@Schema(description = "주최자의 정지 화면")
public record OrganizerSuspensionResponse(
        @Schema(description = "주최자 id", example = "3", requiredMode = REQUIRED)
        long organizerId,

        @Schema(description = "주최자명", example = "별빛기획", requiredMode = REQUIRED)
        String organizerName,

        @Schema(description = "지금 걸려 있는 정지", nullable = true)
        SuspensionItem current,

        @ArraySchema(arraySchema = @Schema(description = "지난 정지 — 최근 것부터", requiredMode = REQUIRED))
        List<SuspensionItem> past,

        @ArraySchema(arraySchema = @Schema(description = "대상으로 고를 수 있는 행사 — 진행 중인 것부터", requiredMode = REQUIRED))
        List<SuspendableEvent> events,

        @ArraySchema(arraySchema = @Schema(description = "영구 정지할 때 함께 차단할 수 있는 운영자", requiredMode = REQUIRED))
        List<SuspendableOperator> operators) {

    static OrganizerSuspensionResponse from(OrganizerSuspensionResult result) {
        List<SuspensionItem> history = result.history().stream().map(suspension -> new SuspensionItem(SuspensionStageCode.from(suspension.stage()),
                suspension.reason(), korean(suspension.suspendedAt()), suspension.endedAt().map(OrganizerSuspensionResponse::korean).orElse(null)))
                .toList();
        return new OrganizerSuspensionResponse(result.organizerId(), result.organizerName(),
                history.stream().filter(item -> item.endedAt() == null).findFirst().orElse(null),
                history.stream().filter(item -> item.endedAt() != null).toList(),
                result.events().stream().map(item -> new SuspendableEvent(item.event().eventId(), item.event().title(),
                        EventStatusCode.from(item.event().status()), item.event().salesHeld(), item.bookers(), item.allBookers())).toList(),
                result.operators().stream().map(operator -> new SuspendableOperator(operator.staffAccountId(), operator.nickname(), operator.email()))
                        .toList());
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    /** 정지 한 번. */
    @Schema(description = "정지 한 번")
    public record SuspensionItem(
            @Schema(description = "단계", requiredMode = REQUIRED)
            SuspensionStageCode stage,

            @Schema(description = "사유", requiredMode = REQUIRED)
            String reason,

            @Schema(description = "정지한 시각", requiredMode = REQUIRED)
            OffsetDateTime suspendedAt,

            @Schema(description = "해제했거나 단계를 바꾼 시각", nullable = true)
            OffsetDateTime endedAt) {
    }

    /** 대상으로 고를 수 있는 행사. */
    @Schema(description = "정지 대상으로 고를 수 있는 행사")
    public record SuspendableEvent(
            @Schema(description = "행사 id", requiredMode = REQUIRED)
            long eventId,

            @Schema(description = "행사 이름", example = "겨울 별빛 콘서트", requiredMode = REQUIRED)
            String title,

            @Schema(description = "상태. 끝난 행사는 지난 회차까지 환불할 때만 의미가 있다", requiredMode = REQUIRED)
            EventStatusCode status,

            @Schema(description = "정지로 판매를 멈춰 두었는지", requiredMode = REQUIRED)
            boolean salesHeld,

            @Schema(description = "남은 회차의 표를 가진 사람 수", example = "204", requiredMode = REQUIRED)
            int bookers,

            @Schema(description = "지난 회차까지 센 사람 수", example = "310", requiredMode = REQUIRED)
            int allBookers) {
    }

    /** 함께 차단할 수 있는 운영자. */
    @Schema(description = "영구 정지할 때 함께 차단할 수 있는 운영자")
    public record SuspendableOperator(
            @Schema(description = "운영진 계정 id", requiredMode = REQUIRED)
            long staffAccountId,

            @Schema(description = "닉네임", requiredMode = REQUIRED)
            String nickname,

            @Schema(description = "이메일", requiredMode = REQUIRED)
            String email) {
    }
}
