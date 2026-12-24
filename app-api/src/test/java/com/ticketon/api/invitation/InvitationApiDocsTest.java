package com.ticketon.api.invitation;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ticketon.api.security.SecurityConfiguration;
import com.ticketon.application.invitation.port.in.ConfirmDirectNoticeUseCase;
import com.ticketon.application.invitation.port.in.GetInvitablePlacesUseCase;
import com.ticketon.application.invitation.port.in.GetInvitationPageUseCase;
import com.ticketon.application.invitation.port.in.GetInvitationsUseCase;
import com.ticketon.application.invitation.port.in.IssueInvitationsUseCase;
import com.ticketon.application.invitation.port.in.RecallInvitationUseCase;
import com.ticketon.application.invitation.port.in.RecommendInvitationSeatsUseCase;
import com.ticketon.application.invitation.port.in.ResendInvitationUseCase;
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

/** 화면 타입은 /v3/api-docs에서 생성된다(npm run api:types). 초대권 API의 요청 · 응답 모양이 명세에 그대로 실리는지 본다. DB 없이 돈다. */
@WebMvcTest(controllers = {InvitationController.class, InvitationPageController.class})
@Import(SecurityConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class, SpringDocWebMvcConfiguration.class})
@DisplayName("초대권 API 명세")
class InvitationApiDocsTest {

    private static final String PATH = "$.paths['/api/organizer/organizers/{organizerId}/events/{eventId}/invitations";
    private static final String SCHEMAS = "$.components.schemas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IssueInvitationsUseCase issueInvitationsUseCase;

    @MockitoBean
    private RecallInvitationUseCase recallInvitationUseCase;

    @MockitoBean
    private ResendInvitationUseCase resendInvitationUseCase;

    @MockitoBean
    private GetInvitablePlacesUseCase getInvitablePlacesUseCase;

    @MockitoBean
    private RecommendInvitationSeatsUseCase recommendInvitationSeatsUseCase;

    @MockitoBean
    private GetInvitationsUseCase getInvitationsUseCase;

    @MockitoBean
    private GetInvitationPageUseCase getInvitationPageUseCase;

    @MockitoBean
    private ConfirmDirectNoticeUseCase confirmDirectNoticeUseCase;

    @Test
    @DisplayName("발권은 201과 링크를, 회수와 다시 보내기는 204를 돌려주고, 확인 · 연락처 · 고른 티켓은 비울 수 있다")
    void operations() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(PATH + "'].post.responses['201'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/IssuedInvitationsResponse"))
                .andExpect(jsonPath(PATH + "/{invitationId}/recall'].post.responses['204']").exists())
                .andExpect(jsonPath(PATH + "/{invitationId}/resend'].post.responses['204']").exists())
                .andExpect(jsonPath(SCHEMAS + ".IssueInvitationsRequest.required",
                        containsInAnyOrder("kind", "sessionIds", "guests", "delivery")))
                .andExpect(jsonPath(SCHEMAS + ".IssueInvitationsRequest.properties.keys()",
                        containsInAnyOrder("kind", "sessionIds", "quantityZoneId", "guests", "delivery", "confirmed")))
                .andExpect(jsonPath(SCHEMAS + ".GuestRequest.required", containsInAnyOrder("recipient")))
                .andExpect(jsonPath(SCHEMAS + ".RecallInvitationRequest.required").doesNotExist())
                .andExpect(jsonPath(SCHEMAS + ".ResendInvitationRequest.required", containsInAnyOrder("delivery")));
    }

    @Test
    @DisplayName("목록과 링크 페이지 — 없을 수 있는 연락처 · 회수한 때 · QR 열쇠는 필수가 아니다")
    void listAndPage() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(PATH + "'].get.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/InvitationListResponse"))
                .andExpect(jsonPath("$.paths['/api/public/invitations/{linkKey}'].get.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/InvitationPageResponse"))
                .andExpect(jsonPath(SCHEMAS + ".InvitationResponse.required", containsInAnyOrder("invitationId", "kind", "recipient", "delivery",
                        "link", "issuedAt", "sessions", "tickets")))
                .andExpect(jsonPath(SCHEMAS + ".IssuedTicketResponse.required",
                        containsInAnyOrder("ticketId", "label", "status", "statusLabel")))
                .andExpect(jsonPath(SCHEMAS + ".InvitationTicketResponse.required",
                        containsInAnyOrder("place", "zoneName", "number", "status", "statusLabel", "enteredSessionIds")));
    }
}
