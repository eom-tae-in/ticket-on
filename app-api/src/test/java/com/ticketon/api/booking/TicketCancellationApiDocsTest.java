package com.ticketon.api.booking;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.ticketon.api.security.SecurityConfiguration;
import com.ticketon.application.booking.port.in.CancelTicketsUseCase;
import com.ticketon.application.booking.port.in.GetCancellationFormUseCase;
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

@WebMvcTest(controllers = TicketCancellationController.class)
@Import(SecurityConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class, SpringDocWebMvcConfiguration.class})
@DisplayName("예매 취소 API 명세")
class TicketCancellationApiDocsTest {

    private static final String SCHEMAS = "$.components.schemas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetCancellationFormUseCase getCancellationFormUseCase;

    @MockitoBean
    private CancelTicketsUseCase cancelTicketsUseCase;

    @Test
    @DisplayName("취소 화면과 취소의 응답, 필수 칸")
    void operations() throws Exception {
        String path = "$.paths['/api/audience/events/{publicAddress}/cancellation']";
        String schema = ".responses['200'].content['application/json'].schema['$ref']";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(path + ".get" + schema).value("#/components/schemas/CancellationFormResponse"))
                .andExpect(jsonPath(path + ".post" + schema).value("#/components/schemas/CancelTicketsResponse"))
                .andExpect(jsonPath(SCHEMAS + ".CancelTicketsRequest.required", containsInAnyOrder("choices", "expectedReturnAmount")))
                .andExpect(jsonPath(SCHEMAS + ".CancellationChoiceRequest.required", containsInAnyOrder("ticketId", "count")))
                .andExpect(jsonPath(SCHEMAS + ".CancellableBookingResponse.required",
                        containsInAnyOrder("bookingId", "bookingNumber", "bookedAt", "choices")))
                .andExpect(jsonPath(SCHEMAS + ".CancellationChoiceResponse.required",
                        containsInAnyOrder("ticketId", "label", "byQuantity", "sessions", "tickets", "performerChanges")));
    }
}
