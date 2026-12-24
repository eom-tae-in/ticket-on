package com.ticketon.api.booking;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ticketon.api.admin.QrReissueReviewController;
import com.ticketon.api.security.SecurityConfiguration;
import com.ticketon.application.admin.port.in.GetQrReissueRequestUseCase;
import com.ticketon.application.admin.port.in.ReissueTicketQrUseCase;
import com.ticketon.application.admin.port.in.RejectQrReissueUseCase;
import com.ticketon.application.booking.port.in.GetQrReissueFormUseCase;
import com.ticketon.application.booking.port.in.RequestQrReissueUseCase;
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

/** QR 재발행 신청과 처리의 요청 · 응답 모양이 명세(/v3/api-docs)에 그대로 실리는지 본다. DB 없이 돈다. */
@WebMvcTest(controllers = {QrReissueController.class, QrReissueReviewController.class})
@Import(SecurityConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class, SpringDocWebMvcConfiguration.class})
@DisplayName("QR 재발행 API 명세")
class QrReissueApiDocsTest {

    private static final String REVIEW = "$.paths['/api/admin/qr-reissue-requests/{requestId}";
    private static final String SCHEMAS = "$.components.schemas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetQrReissueFormUseCase getQrReissueFormUseCase;

    @MockitoBean
    private RequestQrReissueUseCase requestQrReissueUseCase;

    @MockitoBean
    private GetQrReissueRequestUseCase getQrReissueRequestUseCase;

    @MockitoBean
    private ReissueTicketQrUseCase reissueTicketQrUseCase;

    @MockitoBean
    private RejectQrReissueUseCase rejectQrReissueUseCase;

    @Test
    @DisplayName("신청은 티켓과 사유가 필수이고, 직접 적는 글은 기타일 때만이라 필수가 아니다")
    void request() throws Exception {
        String form = "$.paths['/api/audience/bookings/{bookingId}/qr-reissue']";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(form + ".get.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/QrReissueFormResponse"))
                .andExpect(jsonPath(form + ".post.responses['204']").exists())
                .andExpect(jsonPath(SCHEMAS + ".RequestQrReissueRequest.required", containsInAnyOrder("ticketIds", "reason")))
                .andExpect(jsonPath(SCHEMAS + ".RequestQrReissueRequest.properties.reason.enum",
                        containsInAnyOrder("LEAKED", "ACCOUNT_STOLEN", "OTHER")));
    }

    @Test
    @DisplayName("처리는 재발행할 티켓을, 반려는 사유를 받아 204다")
    void review() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(REVIEW + "'].get.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/QrReissueRequestResponse"))
                .andExpect(jsonPath(REVIEW + "/approval'].post.responses['204']").exists())
                .andExpect(jsonPath(REVIEW + "/rejection'].post.responses['204']").exists())
                .andExpect(jsonPath(SCHEMAS + ".ReissueTicketQrRequest.required", containsInAnyOrder("ticketIds")))
                .andExpect(jsonPath(SCHEMAS + ".RejectQrReissueRequest.required", containsInAnyOrder("reason")));
    }
}
