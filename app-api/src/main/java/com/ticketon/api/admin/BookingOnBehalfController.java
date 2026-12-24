package com.ticketon.api.admin;

import com.ticketon.api.booking.CancelTicketsRequest;
import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.AdminBookingResult;
import com.ticketon.application.admin.port.in.CancelBookingOnBehalfUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.booking.CancellationInquiry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 예매 찾기와 대신 취소. 등록 · 취소 · 반려는 조작 기록에 남는다. */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "예매 찾기 · 대신 취소", description = "오류로 못 한 취소를 문의한 시각의 규정대로 대신한다 (docs/08 \"관리자 대신 취소\")")
public class BookingOnBehalfController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final CancelBookingOnBehalfUseCase cancelBookingOnBehalfUseCase;

    public BookingOnBehalfController(CancelBookingOnBehalfUseCase cancelBookingOnBehalfUseCase) {
        this.cancelBookingOnBehalfUseCase = cancelBookingOnBehalfUseCase;
    }

    @Operation(summary = "예매 찾기", description = "예매번호 끝 네 자리 이상이나 예매자 이메일 전체로 찾는다. 없으면 목록이 비어 있다.")
    @PostMapping("/bookings/search")
    public FoundBookingsResponse search(@CurrentAccount AccountRef account, @Valid @RequestBody AdminSearchRequest request) {
        return FoundBookingsResponse.from(cancelBookingOnBehalfUseCase.search(account, request.keyword()));
    }

    @Operation(summary = "예매 건 보기", description = "없으면 404 BOOKING_NOT_FOUND.")
    @GetMapping("/bookings/{bookingId}")
    public AdminBookingResponse get(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long bookingId) {
        AdminBookingResult result = cancelBookingOnBehalfUseCase.getBooking(account, bookingId);
        return AdminBookingResponse.of(result.booking(), result.audienceEmail(),
                result.waitingInquiry().map(CancellationInquiry::id).map(id -> id.orElseThrow()).orElse(null));
    }

    @Operation(summary = "대신 취소 문의 등록", description = "메일을 보고 등록하면 처리 목록에 들어간다. 문의한 시각이 예매 전이거나 아직 오지 않았으면 409 "
            + "CANCELLATION_INQUIRY_TIME_INVALID, 처리하지 않은 문의가 이미 있으면 409 CANCELLATION_INQUIRY_ALREADY_WAITING.")
    @PostMapping("/bookings/{bookingId}/cancellation-inquiries")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterCancellationInquiryResponse register(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long bookingId, @Valid @RequestBody RegisterCancellationInquiryRequest request) {
        return new RegisterCancellationInquiryResponse(cancelBookingOnBehalfUseCase.register(account, bookingId, request.inquiredAt().toInstant(),
                request.errorDescription()));
    }

    @Operation(summary = "대신 취소 문의 처리 화면", description = "환불은 문의한 시각의 규정대로 셈한다. 없으면 404 CANCELLATION_INQUIRY_NOT_FOUND.")
    @GetMapping("/cancellation-inquiries/{inquiryId}")
    public CancellationInquiryResponse review(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long inquiryId) {
        return CancellationInquiryResponse.from(cancelBookingOnBehalfUseCase.review(account, inquiryId));
    }

    @Operation(summary = "대신 취소", description = "고른 티켓을 취소하고 환불한다. 금액은 관리자가 정하지 않는다. 회차가 시작했으면 409 CANCELLATION_CLOSED, "
            + "화면의 금액과 다르면 409 CANCELLATION_REFUND_CHANGED, 이미 처리했으면 409 CANCELLATION_INQUIRY_ALREADY_CLOSED.")
    @PostMapping("/cancellation-inquiries/{inquiryId}/cancellation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long inquiryId,
            @Valid @RequestBody CancelTicketsRequest request) {
        cancelBookingOnBehalfUseCase.cancel(account, inquiryId, request.toChoices(), request.expectedReturnAmount());
    }

    @Operation(summary = "대신 취소 문의 반려", description = "그 시각에 오류가 없었으면 취소하지 않는다. 이미 처리했으면 409 CANCELLATION_INQUIRY_ALREADY_CLOSED.")
    @PostMapping("/cancellation-inquiries/{inquiryId}/rejection")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long inquiryId,
            @Valid @RequestBody AdminActionReasonRequest request) {
        cancelBookingOnBehalfUseCase.reject(account, inquiryId, request.reason());
    }
}
