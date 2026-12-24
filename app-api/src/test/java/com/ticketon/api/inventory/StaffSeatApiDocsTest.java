package com.ticketon.api.inventory;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ticketon.api.security.SecurityConfiguration;
import com.ticketon.application.inventory.port.in.ChangeSeatExclusionUseCase;
import com.ticketon.application.inventory.port.in.ChangeStaffReservationUseCase;
import com.ticketon.application.inventory.port.in.GetStaffSeatsUseCase;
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

/** 화면 타입은 /v3/api-docs에서 생성된다(npm run api:types). 관계자석 API의 요청 · 응답 모양이 명세에 그대로 실리는지 본다. DB 없이 돈다. */
@WebMvcTest(controllers = StaffSeatController.class)
@Import(SecurityConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class, SpringDocWebMvcConfiguration.class})
@DisplayName("관계자석 API 명세")
class StaffSeatApiDocsTest {

    private static final String PATH = "$.paths['/api/organizer/organizers/{organizerId}/events/{eventId}/staff-seats";
    private static final String SCHEMAS = "$.components.schemas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetStaffSeatsUseCase getStaffSeatsUseCase;

    @MockitoBean
    private ChangeSeatExclusionUseCase changeSeatExclusionUseCase;

    @MockitoBean
    private ChangeStaffReservationUseCase changeStaffReservationUseCase;

    @Test
    @DisplayName("보기 · 판매 제외 · 관계자 확보가 모두 회차별 관계자석을 돌려주고, 회차 목록은 비울 수 있다")
    void operations() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(PATH + "'].get.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/StaffSeatsResponse"))
                .andExpect(jsonPath(PATH + "/exclusion'].put.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/StaffSeatsResponse"))
                .andExpect(jsonPath(PATH + "/reservation'].put.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/StaffSeatsResponse"))
                .andExpect(jsonPath(SCHEMAS + ".ChangeSeatExclusionRequest.required", containsInAnyOrder("seatIds", "excluded")))
                .andExpect(jsonPath(SCHEMAS + ".ChangeStaffReservationRequest.required", containsInAnyOrder("zoneId", "count")))
                .andExpect(jsonPath(SCHEMAS + ".SessionStaffSeatsResponse.required", containsInAnyOrder("sessionId", "date",
                        "excludedSeatIds", "invitedSeatIds", "notExcludableSeatIds", "quantityZones")));
    }
}
