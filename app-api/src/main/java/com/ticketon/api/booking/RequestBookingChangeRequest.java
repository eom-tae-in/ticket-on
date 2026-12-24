package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.RequestBookingChangeCommand;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 변경 확정.
 *
 * @param agreedConsents        체크한 확인
 * @param expectedRefundAmount  화면이 보인 환불 합계(원)
 * @param expectedPaymentAmount 화면이 보인 결제 합계(원)
 */
@Schema(description = "변경 확정")
public record RequestBookingChangeRequest(
        @ArraySchema(arraySchema = @Schema(description = "체크한 확인", requiredMode = REQUIRED))
        @NotNull(message = "확인 항목에 체크해 주세요.")
        List<@NotNull(message = "형식이 올바르지 않습니다.") BookingConsentItemCode> agreedConsents,

        @Schema(description = "화면이 보인 환불 합계(원)", example = "40000", requiredMode = REQUIRED)
        @NotNull(message = "형식이 올바르지 않습니다.")
        @PositiveOrZero(message = "형식이 올바르지 않습니다.")
        Long expectedRefundAmount,

        @Schema(description = "화면이 보인 결제 합계(원)", example = "50000", requiredMode = REQUIRED)
        @NotNull(message = "형식이 올바르지 않습니다.")
        @PositiveOrZero(message = "형식이 올바르지 않습니다.")
        Long expectedPaymentAmount) {

    RequestBookingChangeCommand toCommand(AccountRef account, long holdId) {
        return new RequestBookingChangeCommand(account, holdId,
                agreedConsents.stream().map(BookingConsentItemCode::toItem).collect(Collectors.toSet()), expectedRefundAmount,
                expectedPaymentAmount);
    }
}
