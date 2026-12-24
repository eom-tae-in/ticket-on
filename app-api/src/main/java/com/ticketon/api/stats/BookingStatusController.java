package com.ticketon.api.stats;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.stats.port.in.GetBookingStatusUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}/booking-status")
@Tag(name = "예매 현황", description = "판매 · 초대 · 오늘 판매 · 순매출 · 회차와 구역별 · 조기예매 · 쿠폰 · 연령대 — 운영진만 (docs/11 \"예매 현황\")")
public class BookingStatusController {

    private final GetBookingStatusUseCase getBookingStatusUseCase;

    public BookingStatusController(GetBookingStatusUseCase getBookingStatusUseCase) {
        this.getBookingStatusUseCase = getBookingStatusUseCase;
    }

    @Operation(summary = "예매 현황 보기", description = "결제 대기 건과 취소된 티켓은 세지 않고, 초대권은 판매와 따로 센다. 묶음권 한 장은 묶은 회차마다 한 자리다. "
            + "연령대는 예매자가 30명 이상일 때만 비율로 준다(행사 전체와 회차마다 따로 본다). 그 주최자의 운영진이 아니면 403 NOT_ORGANIZER_STAFF, 없거나 "
            + "지운 행사 · 다른 주최자의 행사면 404 EVENT_NOT_FOUND.")
    @GetMapping
    public BookingStatusResponse get(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = "형식이 올바르지 않습니다.") long eventId) {
        return BookingStatusResponse.from(getBookingStatusUseCase.get(actingStaff, eventId));
    }
}
