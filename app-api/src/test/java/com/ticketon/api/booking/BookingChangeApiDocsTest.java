package com.ticketon.api.booking;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.ticketon.api.security.SecurityConfiguration;
import com.ticketon.application.booking.port.in.GetBookingChangeFormUseCase;
import com.ticketon.application.booking.port.in.GetBookingChangeUseCase;
import com.ticketon.application.booking.port.in.RequestBookingChangeUseCase;
import com.ticketon.application.booking.port.in.StartBookingChangeUseCase;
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

@WebMvcTest(controllers = BookingChangeController.class)
@Import(SecurityConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class, SpringDocWebMvcConfiguration.class})
@DisplayName("예매 변경 API 명세")
class BookingChangeApiDocsTest {

    private static final String SCHEMAS = "$.components.schemas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetBookingChangeFormUseCase getBookingChangeFormUseCase;

    @MockitoBean
    private StartBookingChangeUseCase startBookingChangeUseCase;

    @MockitoBean
    private GetBookingChangeUseCase getBookingChangeUseCase;

    @MockitoBean
    private RequestBookingChangeUseCase requestBookingChangeUseCase;

    @Test
    @DisplayName("변경 화면 둘과 시작 · 확정의 응답, 필수 칸")
    void operations() throws Exception {
        String form = "$.paths['/api/audience/bookings/{bookingId}/change']";
        String change = "$.paths['/api/audience/seat-holds/{holdId}/change']";
        String schema = ".content['application/json'].schema['$ref']";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(form + ".get.responses['200']" + schema).value("#/components/schemas/BookingChangeFormResponse"))
                .andExpect(jsonPath(form + ".post.responses['200']" + schema).value("#/components/schemas/SeatHoldResponse"))
                .andExpect(jsonPath(change + ".get.responses['200']" + schema).value("#/components/schemas/BookingChangeResponse"))
                .andExpect(jsonPath(change + ".post.responses['201']" + schema).value("#/components/schemas/PaymentRequestResponse"))
                .andExpect(jsonPath(SCHEMAS + ".StartBookingChangeRequest.required", containsInAnyOrder("ticketIds", "sessionId")))
                .andExpect(jsonPath(SCHEMAS + ".RequestBookingChangeRequest.required",
                        containsInAnyOrder("agreedConsents", "expectedRefundAmount", "expectedPaymentAmount")))
                .andExpect(jsonPath(SCHEMAS + ".ChangeableTicketResponse.required", containsInAnyOrder("ticketId", "label", "sessions")));
    }
}
