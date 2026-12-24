package com.ticketon.api.eventchange;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import com.ticketon.api.security.SecurityConfiguration;
import com.ticketon.application.eventchange.port.in.AnnouncePerformerChangeUseCase;
import com.ticketon.application.eventchange.port.in.CancelEventUseCase;
import com.ticketon.application.eventchange.port.in.CancelSessionUseCase;
import com.ticketon.application.eventchange.port.in.DrawNewFloorPlanUseCase;
import com.ticketon.application.eventchange.port.in.EventChangeRequestsUseCase;
import com.ticketon.application.eventchange.port.in.HandlePerformanceDelayUseCase;
import com.ticketon.application.eventchange.port.in.InterruptPerformanceUseCase;
import com.ticketon.application.eventchange.port.in.RequestPostponementUseCase;
import com.ticketon.application.eventchange.port.in.RequestVenueChangeUseCase;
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

@WebMvcTest(controllers = {EventCancellationController.class, PerformanceDelayController.class,
        PerformerChangeController.class, EventChangeRequestController.class})
@Import(SecurityConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class, SpringDocWebMvcConfiguration.class})
@DisplayName("회차 취소 · 행사 취소 · 공연 중단 · 공연 지연 · 출연자 변경 · 연기와 장소 변경 신청 API 명세")
class EventCancellationApiDocsTest {

    private static final String SCHEMAS = "$.components.schemas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CancelSessionUseCase cancelSessionUseCase;

    @MockitoBean
    private CancelEventUseCase cancelEventUseCase;

    @MockitoBean
    private InterruptPerformanceUseCase interruptPerformanceUseCase;

    @MockitoBean
    private HandlePerformanceDelayUseCase handlePerformanceDelayUseCase;

    @MockitoBean
    private AnnouncePerformerChangeUseCase announcePerformerChangeUseCase;

    @MockitoBean
    private RequestPostponementUseCase requestPostponementUseCase;

    @MockitoBean
    private RequestVenueChangeUseCase requestVenueChangeUseCase;

    @MockitoBean
    private DrawNewFloorPlanUseCase drawNewFloorPlanUseCase;

    @MockitoBean
    private EventChangeRequestsUseCase eventChangeRequestsUseCase;

    @Test
    @DisplayName("다섯 가지 확인과 처리의 응답, 필수 칸")
    void operations() throws Exception {
        String base = "/api/organizer/organizers/{organizerId}/events/{eventId}";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(responseOf(base + "/sessions/{sessionId}/cancellation", "get"))
                        .value("#/components/schemas/SessionCancellationImpactResponse"))
                .andExpect(jsonPath(responseOf(base + "/sessions/{sessionId}/cancellation", "post"))
                        .value("#/components/schemas/CancellationResponse"))
                .andExpect(jsonPath(responseOf(base + "/cancellation", "get")).value("#/components/schemas/EventCancellationImpactResponse"))
                .andExpect(jsonPath(responseOf(base + "/cancellation", "post")).value("#/components/schemas/CancellationResponse"))
                .andExpect(jsonPath(responseOf(base + "/sessions/{sessionId}/interruption", "get"))
                        .value("#/components/schemas/InterruptionImpactResponse"))
                .andExpect(jsonPath(responseOf(base + "/sessions/{sessionId}/delay", "get")).value("#/components/schemas/DelayImpactResponse"))
                .andExpect(jsonPath(responseOf(base + "/sessions/{sessionId}/delay", "post")).value("#/components/schemas/DelayRefundResponse"))
                .andExpect(jsonPath(SCHEMAS + ".DelayImpactResponse.required", containsInAnyOrder("date", "startsAt", "refundableFrom",
                        "tickets", "absentTickets", "refundLines", "refundAmount")))
                .andExpect(jsonPath(responseOf(base + "/sessions/{sessionId}/performer-change", "get"))
                        .value("#/components/schemas/PerformerChangePreviewResponse"))
                .andExpect(jsonPath(SCHEMAS + ".AnnouncePerformerChangeRequest.required", containsInAnyOrder("description")))
                .andExpect(jsonPath(SCHEMAS + ".CancelRequest.required", containsInAnyOrder("cause", "eventTitle")))
                .andExpect(jsonPath(SCHEMAS + ".InterruptPerformanceRequest.required", containsInAnyOrder("cause", "stoppedAt")))
                .andExpect(jsonPath(SCHEMAS + ".CancellationImpactResponse.required",
                        containsInAnyOrder("bookers", "tickets", "invitationTickets", "refundLines", "refundAmount", "compensation")))
                .andExpect(jsonPath(SCHEMAS + ".CancellationResponse.required",
                        containsInAnyOrder("eventStatus", "tickets", "refundAmount", "compensation", "compensationHeld")));
    }

    @Test
    @DisplayName("연기와 장소 변경 신청의 응답, 필수 칸")
    void changeRequests() throws Exception {
        String base = "/api/organizer/organizers/{organizerId}/events/{eventId}";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(responseOf(base + "/sessions/{sessionId}/postponement", "get"))
                        .value("#/components/schemas/PostponementFormResponse"))
                .andExpect(jsonPath(responseOf(base + "/venue-change", "get")).value("#/components/schemas/VenueChangeFormResponse"))
                .andExpect(jsonPath(responseOf(base + "/change-requests", "get")).value("#/components/schemas/PendingEventChangesResponse"))
                .andExpect(jsonPath(SCHEMAS + ".RequestPostponementRequest.required", containsInAnyOrder("date", "reason")))
                .andExpect(jsonPath(SCHEMAS + ".RequestVenueChangeRequest.required", containsInAnyOrder("venueName", "venueAddress", "reason")))
                .andExpect(jsonPath(SCHEMAS + ".RequestVenueChangeRequest.properties.eachSessionOnce").doesNotExist())
                .andExpect(jsonPath(SCHEMAS + ".MovedSession.required", containsInAnyOrder("sessionId", "date")));
    }

    private static String responseOf(String path, String method) {
        return "$.paths['" + path + "']." + method + ".responses['200'].content['application/json'].schema['$ref']";
    }
}
