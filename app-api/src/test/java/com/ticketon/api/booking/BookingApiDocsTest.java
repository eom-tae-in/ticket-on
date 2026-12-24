package com.ticketon.api.booking;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ticketon.api.security.SecurityConfiguration;
import com.ticketon.application.booking.port.in.ApproveBookingPaymentUseCase;
import com.ticketon.application.booking.port.in.GetBookingFormUseCase;
import com.ticketon.application.booking.port.in.ReportPaymentFailureUseCase;
import com.ticketon.application.booking.port.in.RequestBookingUseCase;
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

/** 결제 API의 요청 · 응답 모양이 명세(/v3/api-docs)에 그대로 실리는지 본다. DB 없이 돈다. */
@WebMvcTest(controllers = {BookingController.class, BookingPaymentController.class})
@Import(SecurityConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class, SpringDocWebMvcConfiguration.class})
@DisplayName("결제 API 명세")
class BookingApiDocsTest {

    private static final String HOLD = "$.paths['/api/audience/seat-holds/{holdId}";
    private static final String SCHEMAS = "$.components.schemas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetBookingFormUseCase getBookingFormUseCase;

    @MockitoBean
    private RequestBookingUseCase requestBookingUseCase;

    @MockitoBean
    private ApproveBookingPaymentUseCase approveBookingPaymentUseCase;

    @MockitoBean
    private ReportPaymentFailureUseCase reportPaymentFailureUseCase;

    @Test
    @DisplayName("결제 화면과 결제 요청의 응답, 필수 칸")
    void operations() throws Exception {
        String schema = ".content['application/json'].schema['$ref']";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(HOLD + "/payment-form'].get.responses['200']" + schema).value("#/components/schemas/BookingFormResponse"))
                .andExpect(jsonPath(HOLD + "/bookings'].post.responses['201']" + schema).value("#/components/schemas/PaymentRequestResponse"))
                .andExpect(jsonPath(SCHEMAS + ".RequestBookingRequest.required", containsInAnyOrder("agreedConsents")))
                .andExpect(jsonPath(SCHEMAS + ".BookingFormResponse.required", containsInAnyOrder("holdId", "secondsLeft", "tickets",
                        "couponApplied", "couponDiscount", "totalPrice", "bookerName", "bookerPhoneNumber", "consents")))
                .andExpect(jsonPath(SCHEMAS + ".PaymentRequestResponse.required",
                        containsInAnyOrder("bookingNumber", "amount", "orderName", "secondsLeft")));
    }

    @Test
    @DisplayName("승인과 결제창 실패는 결제가 어디까지 왔는지를 돌려준다")
    void paymentOutcome() throws Exception {
        String schema = ".post.responses['200'].content['application/json'].schema['$ref']";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/audience/bookings/payment-approval']" + schema)
                        .value("#/components/schemas/BookingPaymentResponse"))
                .andExpect(jsonPath("$.paths['/api/audience/bookings/payment-failure']" + schema)
                        .value("#/components/schemas/BookingPaymentResponse"))
                .andExpect(jsonPath(SCHEMAS + ".BookingPaymentResponse.required",
                        containsInAnyOrder("bookingId", "holdId", "publicAddress", "status", "refundedForError", "seatsHeld", "secondsLeft",
                                "change")));
    }
}
