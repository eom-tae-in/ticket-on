package com.ticketon.application.admin.port.in;

import com.ticketon.application.booking.port.in.BookingForAdminResult;
import com.ticketon.application.booking.port.in.CancellationFormResult.Choice;
import com.ticketon.domain.booking.CancellationInquiry;
import java.util.List;

/** @param choices 고를 것 — 금액은 문의한 시각의 규정대로다. 처리한 문의면 비어 있다 */
public record CancellationInquiryReviewResult(CancellationInquiry inquiry, BookingForAdminResult booking, String audienceEmail, List<Choice> choices) {
}
