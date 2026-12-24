package com.ticketon.api.stats;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.api.pricing.DiscountResponse;
import com.ticketon.api.pricing.EarlyBirdStatusCode;
import com.ticketon.application.stats.port.in.BookingStatusResult;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.booking.BookerAgeGroup;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Schema(description = "예매 현황")
public record BookingStatusResponse(
        @Schema(description = "행사 전체의 자리. 취소된 회차는 뺀다", requiredMode = REQUIRED)
        SalesSeatsResponse seats,

        @Schema(description = "오늘(한국 날짜) 팔린 자리. 그 뒤 취소한 자리는 뺀다", example = "14", requiredMode = REQUIRED)
        int soldTodayCount,

        @Schema(description = "순매출(원) — 판매에서 환불을 뺀 값", example = "26560000", requiredMode = REQUIRED)
        long netSalesWon,

        @Schema(description = "환불액(원)", example = "1240000", requiredMode = REQUIRED)
        long refundedWon,

        @Schema(description = "행사 전체의 구역별 자리", requiredMode = REQUIRED)
        List<ZoneSalesResponse> zones,

        @Schema(description = "회차. 시작하는 차례이고 취소된 회차도 있다", requiredMode = REQUIRED)
        List<SessionSalesResponse> sessions,

        @Schema(description = "조기예매. 만든 차례", requiredMode = REQUIRED)
        List<EarlyBirdUseResponse> earlyBirds,

        @Schema(description = "쿠폰. 만든 차례", requiredMode = REQUIRED)
        List<CouponUseResponse> coupons,

        @Schema(description = "행사 전체의 예매자 연령대. 예매자가 30명 미만이면 없다", requiredMode = NOT_REQUIRED)
        BookerAgeGroupsResponse ageGroups,

        @Schema(description = "예매 오픈 알림을 신청한 사람 수. 예매 오픈을 기다리는 동안만 있다", example = "184", requiredMode = NOT_REQUIRED)
        Integer openAlertRequestCount,

        @Schema(description = "몇 시 기준인지", requiredMode = REQUIRED)
        OffsetDateTime countedAt) {

    static BookingStatusResponse from(BookingStatusResult result) {
        BookingStatusResult.Total total = result.total();
        return new BookingStatusResponse(SalesSeatsResponse.from(total.seats()), total.soldToday(), total.netSales(), total.refunded(),
                zonesOf(total.zones()), result.sessions().stream().map(SessionSalesResponse::from).toList(),
                result.earlyBirds().stream().map(EarlyBirdUseResponse::from).toList(),
                result.coupons().stream().map(CouponUseResponse::from).toList(), BookerAgeGroupsResponse.from(result.ageGroups()),
                result.openAlertRequests(), korean(result.now()));
    }

    private static List<ZoneSalesResponse> zonesOf(List<BookingStatusResult.Zone> zones) {
        return zones.stream()
                .map(zone -> new ZoneSalesResponse(zone.zoneId(), zone.name(), zone.color(), SalesSeatsResponse.from(zone.seats())))
                .toList();
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    @Schema(description = "자리 수. 묶음권 한 장은 묶은 회차마다 한 자리다")
    public record SalesSeatsResponse(
            @Schema(description = "팔린 자리. 결제 대기와 취소는 없다", example = "81", requiredMode = REQUIRED)
            int soldCount,

            @Schema(description = "판매 가능한 자리. 관계자석과 판매 제외석을 뺀다", example = "94", requiredMode = REQUIRED)
            int sellableCount,

            @Schema(description = "지금 살 수 있는 자리. 선점 중인 자리도 뺀다", example = "13", requiredMode = REQUIRED)
            int remainingCount,

            @Schema(description = "초대권", example = "4", requiredMode = REQUIRED)
            int invitedCount,

            @Schema(description = "관객에게 팔지 않는 자리. 초대한 자리도 든다", example = "6", requiredMode = REQUIRED)
            int withheldCount) {

        static SalesSeatsResponse from(BookingStatusResult.Seats seats) {
            return new SalesSeatsResponse(seats.sold(), seats.sellable(), seats.remaining(), seats.invited(), seats.withheld());
        }
    }

    @Schema(description = "구역 하나의 자리")
    public record ZoneSalesResponse(
            @Schema(description = "구역 id", example = "11", requiredMode = REQUIRED)
            long zoneId,

            @Schema(description = "구역 이름", example = "R석", requiredMode = REQUIRED)
            String name,

            @Schema(description = "구역 색", example = "#3b82f6", requiredMode = REQUIRED)
            String color,

            @Schema(description = "자리 수", requiredMode = REQUIRED)
            SalesSeatsResponse seats) {
    }

    @Schema(description = "회차 하나의 예매 현황")
    public record SessionSalesResponse(
            @Schema(description = "회차 id", example = "31", requiredMode = REQUIRED)
            long sessionId,

            @Schema(description = "날짜", example = "2026-08-29", requiredMode = REQUIRED)
            LocalDate date,

            @Schema(description = "시작 시각. 종일형이면 없다", type = "string", example = "19:00", requiredMode = NOT_REQUIRED)
            @JsonFormat(pattern = "HH:mm")
            LocalTime startTime,

            @Schema(description = "행사의 며칠째인지", example = "2", requiredMode = REQUIRED)
            int dayNumber,

            @Schema(description = "출연. 적지 않았으면 없다", example = "주연: 김배우", requiredMode = NOT_REQUIRED)
            String performers,

            @Schema(description = "회차 상태", requiredMode = REQUIRED)
            SessionSalesStateCode state,

            @Schema(description = "자리 수. 취소된 회차는 모두 0", requiredMode = REQUIRED)
            SalesSeatsResponse seats,

            @Schema(description = "구역별 자리. 취소된 회차는 비어 있다", requiredMode = REQUIRED)
            List<ZoneSalesResponse> zones,

            @Schema(description = "입장한 티켓. 초대권도 센다", example = "84", requiredMode = REQUIRED)
            int enteredCount,

            @Schema(description = "들어올 수 있던 티켓. 초대권도 센다. 아직 검표를 열지 않은 회차는 0", example = "87", requiredMode = REQUIRED)
            int ticketsToEnterCount,

            @Schema(description = "이 회차 예매자의 연령대. 예매자가 30명 미만이면 없다", requiredMode = NOT_REQUIRED)
            BookerAgeGroupsResponse ageGroups) {

        static SessionSalesResponse from(BookingStatusResult.Session session) {
            return new SessionSalesResponse(session.sessionId(), session.date(), session.startTime(), session.dayNumber(),
                    session.performers(), SessionSalesStateCode.from(session.state()), SalesSeatsResponse.from(session.seats()),
                    zonesOf(session.zones()), session.entered(), session.ticketsToEnter(),
                    BookerAgeGroupsResponse.from(session.ageGroups()));
        }
    }

    @Schema(description = "조기예매 하나의 소진 현황")
    public record EarlyBirdUseResponse(
            @Schema(description = "조기예매 id", example = "3", requiredMode = REQUIRED)
            long earlyBirdId,

            @Schema(description = "할인", requiredMode = REQUIRED)
            DiscountResponse discount,

            @Schema(description = "시작", requiredMode = REQUIRED)
            OffsetDateTime startsAt,

            @Schema(description = "끝", requiredMode = REQUIRED)
            OffsetDateTime endsAt,

            @Schema(description = "지금 상태", requiredMode = REQUIRED)
            EarlyBirdStatusCode status,

            @Schema(description = "수량. 기간만 있는 조기예매면 없다", example = "50", requiredMode = NOT_REQUIRED)
            Integer quantity,

            @Schema(description = "쓰인 수. 취소해도 줄지 않는다", example = "32", requiredMode = REQUIRED)
            int claimedCount) {

        static EarlyBirdUseResponse from(BookingStatusResult.EarlyBirdUse use) {
            return new EarlyBirdUseResponse(use.earlyBirdId(), DiscountResponse.from(use.discount()), korean(use.startsAt()),
                    korean(use.endsAt()), EarlyBirdStatusCode.from(use.status()), use.quantity(), use.claimed());
        }
    }

    @Schema(description = "쿠폰 하나의 사용 현황")
    public record CouponUseResponse(
            @Schema(description = "쿠폰 id", example = "5", requiredMode = REQUIRED)
            long couponId,

            @Schema(description = "코드", example = "SPRING10", requiredMode = REQUIRED)
            String code,

            @Schema(description = "할인", requiredMode = REQUIRED)
            DiscountResponse discount,

            @Schema(description = "전체 사용 가능 횟수", example = "100", requiredMode = REQUIRED)
            int usageLimit,

            @Schema(description = "쓴 예매 건 수", example = "12", requiredMode = REQUIRED)
            int usedCount) {

        static CouponUseResponse from(BookingStatusResult.CouponUse use) {
            return new CouponUseResponse(use.couponId(), use.code(), DiscountResponse.from(use.discount()), use.usageLimit(), use.used());
        }
    }

    @Schema(description = "예매자 연령대. 예매한 분이 직접 입력한 생년월일 기준이고, 함께 온 일행과 초대권은 들지 않는다. 연령대마다의 인원수는 주지 않는다")
    public record BookerAgeGroupsResponse(
            @Schema(description = "예매자 수. 여러 장을 사도 한 명이다", example = "214", requiredMode = REQUIRED)
            int bookerCount,

            @Schema(description = "10대(%)", example = "4", requiredMode = REQUIRED)
            int teensPercent,

            @Schema(description = "20대(%)", example = "38", requiredMode = REQUIRED)
            int twentiesPercent,

            @Schema(description = "30대(%)", example = "31", requiredMode = REQUIRED)
            int thirtiesPercent,

            @Schema(description = "40대(%)", example = "18", requiredMode = REQUIRED)
            int fortiesPercent,

            @Schema(description = "50대 이상(%)", example = "9", requiredMode = REQUIRED)
            int fiftiesAndOverPercent) {

        static BookerAgeGroupsResponse from(BookingStatusResult.AgeGroups ageGroups) {
            if (ageGroups == null) {
                return null;
            }
            Map<BookerAgeGroup, Integer> percents = ageGroups.percents();
            return new BookerAgeGroupsResponse(ageGroups.bookers(), percents.get(BookerAgeGroup.TEENS),
                    percents.get(BookerAgeGroup.TWENTIES), percents.get(BookerAgeGroup.THIRTIES), percents.get(BookerAgeGroup.FORTIES),
                    percents.get(BookerAgeGroup.FIFTIES_AND_OVER));
        }
    }
}
