package com.ticketon.api.booking;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.booking.port.in.RequestBookingCommand;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 결제 요청.
 *
 * @param couponCode     쿠폰 코드
 * @param agreedConsents 체크한 확인
 */
@Schema(description = "결제 요청")
public record RequestBookingRequest(
        @Schema(description = "쿠폰 코드. 쓰지 않으면 비운다", example = "SPRING20", requiredMode = NOT_REQUIRED, nullable = true)
        String couponCode,

        @ArraySchema(arraySchema = @Schema(description = "체크한 확인", requiredMode = REQUIRED))
        @NotNull(message = "확인 항목에 체크해 주세요.")
        List<@NotNull(message = "형식이 올바르지 않습니다.") BookingConsentItemCode> agreedConsents) {

    RequestBookingCommand toCommand(AccountRef account, long holdId) {
        return new RequestBookingCommand(account, holdId, couponCode,
                agreedConsents.stream().map(BookingConsentItemCode::toItem).collect(Collectors.toSet()));
    }
}
