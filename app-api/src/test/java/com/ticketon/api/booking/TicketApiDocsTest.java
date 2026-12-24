package com.ticketon.api.booking;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.ticketon.api.security.SecurityConfiguration;
import com.ticketon.application.booking.port.in.ForfeitBundleDayUseCase;
import com.ticketon.application.booking.port.in.GetBundleDayForfeitFormUseCase;
import com.ticketon.application.booking.port.in.GetSharedTicketUseCase;
import com.ticketon.application.booking.port.in.GetTicketQrUseCase;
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

/** 티켓 API의 응답 모양이 명세(/v3/api-docs)에 그대로 실리는지 본다. DB 없이 돈다. */
@WebMvcTest(controllers = {TicketController.class, BundleDayForfeitController.class})
@Import(SecurityConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class, SpringDocWebMvcConfiguration.class})
@DisplayName("티켓 API 명세")
class TicketApiDocsTest {

    private static final String SCHEMAS = "$.components.schemas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetTicketQrUseCase getTicketQrUseCase;

    @MockitoBean
    private GetSharedTicketUseCase getSharedTicketUseCase;

    @MockitoBean
    private GetBundleDayForfeitFormUseCase getBundleDayForfeitFormUseCase;

    @MockitoBean
    private ForfeitBundleDayUseCase forfeitBundleDayUseCase;

    @Test
    @DisplayName("QR 보기와 공유 링크의 응답과 필수 칸")
    void operations() throws Exception {
        String schema = "'].get.responses['200'].content['application/json'].schema['$ref']";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/audience/tickets/{ticketId}" + schema).value("#/components/schemas/TicketQrResponse"))
                .andExpect(jsonPath("$.paths['/api/public/shared-tickets/{qrKey}" + schema).value("#/components/schemas/SharedTicketResponse"))
                .andExpect(jsonPath(SCHEMAS + ".QrResponse.required", containsInAnyOrder("ticketId", "qrKey", "face")))
                .andExpect(jsonPath(SCHEMAS + ".SharedTicketResponse.required").doesNotExist())
                .andExpect(jsonPath(SCHEMAS + ".InvalidResponse.required", containsInAnyOrder("reason", "title")));
    }

    @Test
    @DisplayName("묶음권 하루 포기는 회차를 받아 204이고, 묶음권 이름만 비어 있을 수 있다")
    void dayForfeit() throws Exception {
        String path = "$.paths['/api/audience/tickets/{ticketId}/day-forfeit']";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(path + ".get.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/BundleDayForfeitFormResponse"))
                .andExpect(jsonPath(path + ".post.responses['204']").exists())
                .andExpect(jsonPath(SCHEMAS + ".ForfeitBundleDayRequest.required", containsInAnyOrder("sessionId")))
                .andExpect(jsonPath(SCHEMAS + ".BundleDayForfeitFormResponse.required", containsInAnyOrder("ticketId", "eventTitle", "label",
                        "sessions", "paidAmount", "discountKind", "discountAmount", "days")));
    }
}
