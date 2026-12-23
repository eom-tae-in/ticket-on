package com.ticketon.api.booking;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ticketon.api.security.SecurityConfiguration;
import com.ticketon.application.booking.port.in.CancelUnconfirmedTicketsUseCase;
import com.ticketon.application.booking.port.in.ChooseTicketQuantityUseCase;
import com.ticketon.application.booking.port.in.ConfirmRegularPriceUseCase;
import com.ticketon.application.booking.port.in.GetSeatHoldUseCase;
import com.ticketon.application.booking.port.in.GetSeatSelectionUseCase;
import com.ticketon.application.booking.port.in.HoldSeatUseCase;
import com.ticketon.application.booking.port.in.ReleaseSeatUseCase;
import com.ticketon.application.booking.port.in.StartSeatHoldUseCase;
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

/** 화면 타입은 /v3/api-docs에서 생성된다(npm run api:types). 좌석 · 매수 선택 API의 요청 · 응답 모양이 명세에 그대로 실리는지 본다. DB 없이 돈다. */
@WebMvcTest(controllers = SeatHoldController.class)
@Import(SecurityConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class, SpringDocWebMvcConfiguration.class})
@DisplayName("좌석 · 매수 선택 API 명세")
class SeatHoldApiDocsTest {

    private static final String HOLD = "$.paths['/api/audience/seat-holds/{holdId}";
    private static final String SCHEMAS = "$.components.schemas";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StartSeatHoldUseCase startSeatHoldUseCase;

    @MockitoBean
    private GetSeatHoldUseCase getSeatHoldUseCase;

    @MockitoBean
    private GetSeatSelectionUseCase getSeatSelectionUseCase;

    @MockitoBean
    private HoldSeatUseCase holdSeatUseCase;

    @MockitoBean
    private ReleaseSeatUseCase releaseSeatUseCase;

    @MockitoBean
    private ChooseTicketQuantityUseCase chooseTicketQuantityUseCase;

    @MockitoBean
    private ConfirmRegularPriceUseCase confirmRegularPriceUseCase;

    @MockitoBean
    private CancelUnconfirmedTicketsUseCase cancelUnconfirmedTicketsUseCase;

    @Test
    @DisplayName("시작 · 고르기 · 놓기 · 매수는 고른 것 전체를, 선택 화면은 구역과 좌석을 돌려준다")
    void operations() throws Exception {
        String holdSchema = "#/components/schemas/SeatHoldResponse";
        String response = ".responses['200'].content['application/json'].schema['$ref']";
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/audience/events/{publicAddress}/seat-holds'].post" + response).value(holdSchema))
                .andExpect(jsonPath(HOLD + "'].get" + response).value(holdSchema))
                .andExpect(jsonPath(HOLD + "/seats/{seatId}'].put" + response).value(holdSchema))
                .andExpect(jsonPath(HOLD + "/seats/{seatId}'].delete" + response).value(holdSchema))
                .andExpect(jsonPath(HOLD + "/quantity'].put" + response).value(holdSchema))
                .andExpect(jsonPath(HOLD + "/regular-price/confirm'].post" + response).value(holdSchema))
                .andExpect(jsonPath(HOLD + "/regular-price/cancel'].post" + response).value(holdSchema))
                .andExpect(jsonPath(HOLD + "/seat-selection'].get" + response).value("#/components/schemas/SeatSelectionResponse"));
    }

    @Test
    @DisplayName("필수 칸 — 비어 있을 수 있는 값만 필수가 아니고, 검증용 이름은 명세에 새지 않는다")
    void requiredFields() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath(SCHEMAS + ".StartSeatHoldRequest.required", containsInAnyOrder("sessionIds")))
                .andExpect(jsonPath(SCHEMAS + ".StartSeatHoldRequest.properties.singleSessionUnlessBundle").doesNotExist())
                .andExpect(jsonPath(SCHEMAS + ".ChooseTicketQuantityRequest.required", containsInAnyOrder("zoneId", "count")))
                .andExpect(jsonPath(SCHEMAS + ".SeatHoldResponse.required", containsInAnyOrder("holdId", "sessionIds", "inPayment", "secondsLeft",
                        "maxTickets", "tickets", "totalPrice", "awaitsRegularPriceConfirmation")))
                .andExpect(jsonPath(SCHEMAS + ".SeatChoiceResponse.required",
                        containsInAnyOrder("seatId", "gridRow", "gridColumn", "zoneId", "attribute", "state")));
    }
}
