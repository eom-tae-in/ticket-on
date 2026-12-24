package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.admin.port.in.FoundBookingsResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** 예매 찾기 결과({@link FoundBookingsResult}). */
@Schema(description = "예매 찾기 결과")
public record FoundBookingsResponse(
        @ArraySchema(arraySchema = @Schema(description = "찾은 예매 — 최근에 예매한 것부터", requiredMode = REQUIRED))
        List<FoundBookingItem> bookings,

        @Schema(description = "다 보이지 못할 만큼 많은지. 그러면 예매번호를 더 적거나 이메일로 찾는다", requiredMode = REQUIRED)
        boolean more) {

    static FoundBookingsResponse from(FoundBookingsResult result) {
        return new FoundBookingsResponse(result.bookings().stream().map(booking -> new FoundBookingItem(booking.bookingId(),
                booking.number().shown(), booking.eventTitle(), booking.audienceEmail(), booking.firstDate(), booking.tickets(),
                booking.liveTickets(), booking.bookedAt().atZone(KoreanTime.ZONE).toOffsetDateTime())).toList(), result.more());
    }

    /** 찾은 예매 한 줄. */
    @Schema(description = "찾은 예매 한 줄")
    public record FoundBookingItem(
            @Schema(description = "예매 건 id", requiredMode = REQUIRED)
            long bookingId,

            @Schema(description = "보이는 예매번호", example = "...0134", requiredMode = REQUIRED)
            String bookingNumber,

            @Schema(description = "행사 이름", requiredMode = REQUIRED)
            String eventTitle,

            @Schema(description = "예매자 이메일. 탈퇴했으면 null", nullable = true)
            String audienceEmail,

            @Schema(description = "가장 이른 관람일", requiredMode = REQUIRED)
            LocalDate firstDate,

            @Schema(description = "산 티켓 수", requiredMode = REQUIRED)
            int tickets,

            @Schema(description = "취소되지 않은 티켓 수", requiredMode = REQUIRED)
            int liveTickets,

            @Schema(description = "예매한 시각", requiredMode = REQUIRED)
            OffsetDateTime bookedAt) {
    }
}
