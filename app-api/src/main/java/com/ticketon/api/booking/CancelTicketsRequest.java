package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.CancelTicketsCommand;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.EventPublicAddress;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;

/**
 * 예매 취소 요청.
 *
 * @param choices              고른 것
 * @param expectedReturnAmount 화면이 보인 환불 예정 금액(원)
 */
@Schema(description = "예매 취소")
public record CancelTicketsRequest(
        @ArraySchema(arraySchema = @Schema(description = "고른 것, 하나 이상", requiredMode = REQUIRED))
        @NotEmpty(message = "취소할 티켓을 선택해 주세요.")
        List<@NotNull(message = "취소할 티켓을 선택해 주세요.") @Valid CancellationChoiceRequest> choices,

        @Schema(description = "화면이 보인 환불 예정 금액(원). 배상이 있으면 더한 금액", example = "88000", requiredMode = REQUIRED)
        @NotNull(message = "형식이 올바르지 않습니다.")
        @PositiveOrZero(message = "형식이 올바르지 않습니다.")
        Long expectedReturnAmount) {

    /**
     * 고른 것 하나.
     *
     * @param ticketId 취소 화면이 준 티켓 id
     * @param count    취소할 매수
     */
    @Schema(description = "취소할 것 하나")
    public record CancellationChoiceRequest(
            @Schema(description = "취소 화면이 준 티켓 id", example = "501", requiredMode = REQUIRED)
            @NotNull(message = "취소할 티켓을 선택해 주세요.")
            @Positive(message = "형식이 올바르지 않습니다.")
            Long ticketId,

            @Schema(description = "취소할 매수. 지정석이면 1", example = "1", requiredMode = REQUIRED)
            @NotNull(message = "취소할 매수를 선택해 주세요.")
            @Positive(message = "취소할 매수를 선택해 주세요.")
            Integer count) {
    }

    CancelTicketsCommand toCommand(AccountRef account, EventPublicAddress publicAddress) {
        return new CancelTicketsCommand(account, publicAddress, toChoices(), expectedReturnAmount);
    }

    /** 관리자의 대신 취소도 같은 것을 받는다. */
    public List<CancelTicketsCommand.Choice> toChoices() {
        return choices.stream().map(choice -> new CancelTicketsCommand.Choice(choice.ticketId(), choice.count())).toList();
    }
}
