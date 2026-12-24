package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.checkin.port.in.EntryJudgementResult;
import com.ticketon.domain.checkin.CheckinSignal;
import com.ticketon.domain.checkin.EntryResult;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "검표 결과")
public record EntryJudgementResponse(
        @Schema(description = "결과", requiredMode = REQUIRED)
        EntryResult result,

        @Schema(description = "신호 — 화면 색 · 아이콘 · 소리", requiredMode = REQUIRED)
        CheckinSignal signal,

        @Schema(description = "큰 문구", example = "이미 입장한 티켓", requiredMode = REQUIRED)
        String title,

        @Schema(description = "그 아래 한 줄", example = "최초 입장 12:41 · 정문", requiredMode = NOT_REQUIRED)
        String message,

        @Schema(description = "크게 보일 자리. 들어갈 수 있는 티켓에만 있다", example = "스탠딩A · 8/29 입장분", requiredMode = NOT_REQUIRED)
        String headline,

        @Schema(description = "자리 아래 작게", example = "3일권 (8/28~8/30) · 2일차", requiredMode = NOT_REQUIRED)
        String detail,

        @Schema(description = "[그래도 입장 처리]를 보일지", requiredMode = REQUIRED)
        boolean canForce) {

    static EntryJudgementResponse from(EntryJudgementResult result) {
        return new EntryJudgementResponse(result.result(), result.signal(), result.title(), result.message(), result.headline(), result.detail(),
                result.canForce());
    }
}
