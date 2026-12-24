package com.ticketon.api.booking;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.ticketon.api.security.SecurityConfiguration;
import com.ticketon.application.booking.port.in.GetBookingHistoryUseCase;
import com.ticketon.application.booking.port.in.GetBookingSummaryUseCase;
import com.ticketon.application.booking.port.in.GetPaymentHistoryUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** 예매 내역 API의 응답 모양이 명세(/v3/api-docs)에 그대로 실리는지 본다. DB 없이 돈다. */
@WebMvcTest(controllers = BookingHistoryController.class)
@Import(SecurityConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class, SpringDocWebMvcConfiguration.class})
@DisplayName("예매 내역 API 명세")
class BookingHistoryApiDocsTest {

    private static final String SCHEMAS = "$.components.schemas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetBookingHistoryUseCase getBookingHistoryUseCase;

    @MockitoBean
    private GetBookingSummaryUseCase getBookingSummaryUseCase;

    @MockitoBean
    private GetPaymentHistoryUseCase getPaymentHistoryUseCase;

    @Test
    @DisplayName("예매 내역, 완료 화면, 결제 · 환불 내역의 응답과 필수 칸")
    void operations() throws Exception {
        String schema = "'].get.responses['200'].content['application/json'].schema['$ref']";
        String bookings = "$.paths['/api/audience/bookings";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(bookings + schema).value("#/components/schemas/BookingHistoryResponse"))
                .andExpect(jsonPath(bookings + "/{bookingId}" + schema).value("#/components/schemas/BookingSummaryResponse"))
                .andExpect(jsonPath(bookings + "/{bookingId}/payment-history" + schema).value("#/components/schemas/PaymentHistoryResponse"))
                .andExpect(jsonPath(SCHEMAS + ".BookingLineResponse.required",
                        containsInAnyOrder("bookingId", "bookingNumber", "bookedAt", "tickets", "netPaidAmount")))
                .andExpect(jsonPath(SCHEMAS + ".TicketLineResponse.required", containsInAnyOrder("ticketId", "label", "number", "price",
                        "discountKind", "status", "statusLabel", "showsQr", "sessions", "forfeitedDays", "forfeitableDates")))
                .andExpect(jsonPath(SCHEMAS + ".TicketSessionResponse.required", containsInAnyOrder("date", "forfeited", "cancelled", "entered")));
    }
}
