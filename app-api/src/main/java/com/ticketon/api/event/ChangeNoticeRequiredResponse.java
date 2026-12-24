package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.error.ErrorResponse;
import com.ticketon.application.event.port.in.ChangeComparison;
import com.ticketon.application.event.port.in.ChangeNoticeRequiredException;
import com.ticketon.domain.event.EventErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 예매자에게 알릴지 고르지 않아 저장하지 않았다는 응답 — 공통 오류 응답에 "예매자에게 알릴까요?" 창에 보일 것을 더했다. */
@Schema(description = "예매자에게 알릴지 골라야 저장된다(code는 CHANGE_NOTICE_REQUIRED). 창에 보일 비교와 예매자 수를 담는다.")
public record ChangeNoticeRequiredResponse(
        @Schema(description = "CHANGE_NOTICE_REQUIRED", example = "CHANGE_NOTICE_REQUIRED", requiredMode = REQUIRED)
        String code,
        @Schema(description = "사용자에게 보여 줄 문구", requiredMode = REQUIRED)
        String message,
        @Schema(description = "언제나 빈 배열", requiredMode = REQUIRED)
        List<ErrorResponse.FieldError> fieldErrors,
        @Schema(description = "바뀌는 것마다 한 줄", requiredMode = REQUIRED)
        List<Change> changes,
        @Schema(description = "알리면 받는 예매자 수", example = "312", requiredMode = REQUIRED)
        int audienceCount) {

    static ChangeNoticeRequiredResponse from(ChangeNoticeRequiredException exception) {
        EventErrorCode code = EventErrorCode.CHANGE_NOTICE_REQUIRED;
        return new ChangeNoticeRequiredResponse(code.code(), code.message(), List.of(),
                exception.changes().stream().map(Change::from).toList(), exception.audienceCount());
    }

    /** 변경 하나의 비교. */
    @Schema(name = "ChangeNoticeComparison", description = "변경 하나의 비교")
    public record Change(
            @Schema(description = "무엇이 바뀌는지", requiredMode = REQUIRED)
            ChangeNoticeTargetCode target,
            @Schema(description = "바꾸기 전. 포스터는 공개 주소", requiredMode = REQUIRED)
            String before,
            @Schema(description = "바꾼 뒤. 포스터는 아직 저장하지 않아 null", requiredMode = REQUIRED, nullable = true)
            String after) {

        private static Change from(ChangeComparison comparison) {
            return new Change(ChangeNoticeTargetCode.from(comparison.target()), comparison.before(), comparison.after());
        }
    }
}
