package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.StartSeatHoldCommand;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.EventViewingPass;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import java.util.OptionalLong;

/**
 * 좌석(매수) 선택 시작 요청.
 *
 * @param sessionIds      고른 회차
 * @param bundleProductId 묶음권 상품
 */
@Schema(description = "좌석(매수) 선택 시작")
public record StartSeatHoldRequest(
        @ArraySchema(arraySchema = @Schema(description = "고른 회차 — 하나. 묶음권이면 묶은 날짜마다 하나씩", example = "[101]", requiredMode = REQUIRED))
        @NotEmpty(message = "회차를 선택해 주세요.")
        List<@NotNull(message = "회차를 선택해 주세요.") @Positive(message = "형식이 올바르지 않습니다.") Long> sessionIds,

        @Schema(description = "묶음권이면 그 상품 id. 아니면 null", example = "5", requiredMode = NOT_REQUIRED, nullable = true)
        @Positive(message = "형식이 올바르지 않습니다.")
        Long bundleProductId) {

    /** 묶음권이 아니면 회차는 하나다. */
    @AssertTrue(message = "회차를 하나만 선택해 주세요.")
    @Schema(hidden = true)
    public boolean isSingleSessionUnlessBundle() {
        return bundleProductId != null || sessionIds == null || sessionIds.size() <= 1;
    }

    StartSeatHoldCommand toCommand(AccountRef account, EventPublicAddress publicAddress, EventViewingPass viewingPass) {
        return new StartSeatHoldCommand(account, publicAddress, viewingPass, sessionIds,
                bundleProductId == null ? OptionalLong.empty() : OptionalLong.of(bundleProductId));
    }
}
