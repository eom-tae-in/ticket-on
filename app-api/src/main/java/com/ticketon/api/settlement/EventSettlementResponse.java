package com.ticketon.api.settlement;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.settlement.port.in.EventSettlementResult;
import com.ticketon.application.settlement.query.SettlementDeduction;
import com.ticketon.application.settlement.query.ZoneSales;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

/** 주최자 정산 화면({@link EventSettlementResult}). */
@Schema(description = "주최자 정산 화면")
public record EventSettlementResponse(
        @Schema(description = "정산이 어디까지 왔는지", requiredMode = REQUIRED)
        SettlementStateCode state,
        @Schema(description = "정산 예정일. 끝나는 날을 아직 모르면 없다", example = "2026-12-23", requiredMode = NOT_REQUIRED)
        LocalDate dueDate,
        @Schema(description = "정산을 마친 시각. 마치기 전이면 없다", requiredMode = NOT_REQUIRED)
        OffsetDateTime completedAt,
        @Schema(description = "모든 회차가 취소된 행사인지. 예정일을 취소한 날부터 센다", requiredMode = REQUIRED)
        boolean cancelled,
        @Schema(description = "정산 대상 기간의 첫날. 회차가 없으면 없다", example = "2026-12-04", requiredMode = NOT_REQUIRED)
        LocalDate firstDate,
        @Schema(description = "정산 대상 기간의 마지막 날. 회차가 없으면 없다", example = "2026-12-13", requiredMode = NOT_REQUIRED)
        LocalDate lastDate,
        @Schema(description = "판 티켓 수. 뒤에 취소한 티켓도 들고 초대권은 들지 않는다", example = "688", requiredMode = REQUIRED)
        int soldTickets,
        @Schema(description = "초대권 티켓 수", example = "31", requiredMode = REQUIRED)
        int invitedTickets,
        @Schema(description = "금액. 마친 정산이면 그때의 금액이다", requiredMode = REQUIRED)
        SettlementAmountsResponse amounts,
        @Schema(description = "배상과 지연 환급의 까닭마다 한 줄", requiredMode = REQUIRED)
        List<SettlementDeductionResponse> deductions,
        @Schema(description = "회차별 판매액. 판 티켓이 있는 회차만, 시작하는 차례", requiredMode = REQUIRED)
        List<SessionSalesAmountResponse> sessions,
        @Schema(description = "불가항력 확인을 기다리는 취소가 있는지. 배상액이 바뀔 수 있다", requiredMode = REQUIRED)
        boolean compensationUndecided,
        @Schema(description = "이 주최자가 지금 내야 할 미수금(원)", example = "0", requiredMode = REQUIRED)
        long openReceivable) {

    static EventSettlementResponse from(EventSettlementResult result) {
        return new EventSettlementResponse(SettlementStateCode.from(result.state()), result.dueDate(),
                result.completedAt() == null ? null : result.completedAt().atZone(KoreanTime.ZONE).toOffsetDateTime(), result.cancelled(),
                result.firstDate(), result.lastDate(), result.totals().soldTickets(), result.totals().invitedTickets(),
                SettlementAmountsResponse.from(result.amounts()),
                result.deductions().stream().map(SettlementDeductionResponse::from).toList(),
                result.sales().stream().collect(Collectors.groupingBy(ZoneSales::sessionId, LinkedHashMap::new, Collectors.toList())).values()
                        .stream().map(SessionSalesAmountResponse::from).toList(),
                result.compensationUndecided(), result.openReceivable().won());
    }

    @Schema(description = "정산에서 빼는 배상 · 지연 환급 한 줄")
    public record SettlementDeductionResponse(
            @Schema(description = "까닭", requiredMode = REQUIRED)
            SettlementDeductionCauseCode cause,
            @Schema(description = "대상 티켓의 관람일", requiredMode = REQUIRED)
            List<LocalDate> dates,
            @Schema(description = "티켓 수", example = "9", requiredMode = REQUIRED)
            int ticketCount,
            @Schema(description = "금액(원)", example = "36000", requiredMode = REQUIRED)
            long amount) {

        static SettlementDeductionResponse from(SettlementDeduction deduction) {
            return new SettlementDeductionResponse(SettlementDeductionCauseCode.from(deduction.cause()), deduction.dates(), deduction.tickets(),
                    deduction.amount());
        }
    }

    @Schema(description = "회차 하나의 판매액")
    public record SessionSalesAmountResponse(
            @Schema(description = "회차 id", example = "31", requiredMode = REQUIRED)
            long sessionId,
            @Schema(description = "날짜", example = "2026-12-11", requiredMode = REQUIRED)
            LocalDate date,
            @Schema(description = "시작 시각. 종일형이면 없다", type = "string", example = "19:30", requiredMode = NOT_REQUIRED)
            @JsonFormat(pattern = "HH:mm")
            LocalTime startTime,
            @Schema(description = "취소된 회차인지", requiredMode = REQUIRED)
            boolean cancelled,
            @Schema(description = "판매액(원). 묶음권은 그날 몫으로 나눈다", example = "4200000", requiredMode = REQUIRED)
            long amount,
            @Schema(description = "구역별 판매액", requiredMode = REQUIRED)
            List<ZoneSalesAmountResponse> zones) {

        static SessionSalesAmountResponse from(List<ZoneSales> zones) {
            ZoneSales session = zones.getFirst();
            return new SessionSalesAmountResponse(session.sessionId(), session.date(), session.startTime(), session.cancelled(),
                    zones.stream().mapToLong(ZoneSales::sales).sum(), zones.stream().map(ZoneSalesAmountResponse::from).toList());
        }
    }

    @Schema(description = "구역 하나의 판매액")
    public record ZoneSalesAmountResponse(
            @Schema(description = "구역 id", example = "11", requiredMode = REQUIRED)
            long zoneId,
            @Schema(description = "구역 이름", example = "R석", requiredMode = REQUIRED)
            String name,
            @Schema(description = "티켓 수. 묶음권은 회차마다 센다", example = "52", requiredMode = REQUIRED)
            int ticketCount,
            @Schema(description = "판매액(원)", example = "2600000", requiredMode = REQUIRED)
            long amount) {

        static ZoneSalesAmountResponse from(ZoneSales zone) {
            return new ZoneSalesAmountResponse(zone.zoneId(), zone.zoneName(), zone.tickets(), zone.sales());
        }
    }
}
