package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.ticketon.application.booking.port.in.PublicEventResult;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.event.EventBasicInformation;
import com.ticketon.domain.event.OperatingHours;
import com.ticketon.domain.event.SessionStatus;
import com.ticketon.domain.inventory.RemainingSeatsBadge;
import com.ticketon.domain.organizer.BusinessInformation;
import com.ticketon.domain.policy.CancellationFeeTier;
import com.ticketon.domain.pricing.EarlyBirdUrgency;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

@Schema(description = "행사 상세")
public record PublicEventResponse(
        @Schema(description = "서버의 지금 시각(한국 시각) — 오픈 카운트다운의 기준", example = "2026-02-27T07:47:15+09:00", requiredMode = REQUIRED)
        OffsetDateTime serverTime,

        @Schema(description = "미리보기 링크로 열었는지 — 상태와 상관없이 예매할 수 없다", requiredMode = REQUIRED)
        boolean preview,

        @Schema(description = "지금 시각을 반영한 행사 상태", requiredMode = REQUIRED)
        EventStatusCode status,

        @Schema(description = "예매 오픈 시각(한국 시각). 정하지 않았으면 null", example = "2026-03-01T10:00:00+09:00", requiredMode = NOT_REQUIRED, nullable = true)
        OffsetDateTime bookingOpensAt,

        @Schema(description = "판매 중단 중이고 주최자가 사유를 적었으면 그 사유", example = "무대 점검이 길어지고 있습니다", requiredMode = NOT_REQUIRED, nullable = true)
        String pauseReason,

        @Schema(description = "끝난 행사의 마지막 회차 날짜. 끝나지 않았으면 null", example = "2026-03-22", requiredMode = NOT_REQUIRED, nullable = true)
        LocalDate endedOn,

        @Schema(description = "행사 페이지 주소에 쓰는 값", example = "Pq7rS2tU9vW4xY6zA1bC3dE5fG8hJ0kL", requiredMode = REQUIRED)
        String publicAddress,

        @Schema(description = "제목", example = "2026 봄 정기공연 〈열두 번째 달〉", requiredMode = REQUIRED)
        String title,

        @Schema(description = "유형", requiredMode = REQUIRED)
        EventTypeCode type,

        @Schema(description = "카테고리 — 기타면 주최자가 적은 장르명", example = "연극", requiredMode = REQUIRED)
        String categoryName,

        @Schema(description = "포스터의 공개 주소. 없으면 null", requiredMode = NOT_REQUIRED, nullable = true)
        String posterUrl,

        @Schema(description = "소개", requiredMode = REQUIRED)
        String introduction,

        @Schema(description = "공연장 이름", example = "새벽 소극장", requiredMode = REQUIRED)
        String venueName,

        @Schema(description = "공연장 주소", example = "서울특별시 종로구 대학로 1", requiredMode = REQUIRED)
        String venueAddress,

        @Schema(description = "상세 안내. 없으면 null", example = "건물 지하 1층", requiredMode = NOT_REQUIRED, nullable = true)
        String venueDetails,

        @Schema(description = "지도 링크. 없으면 null", requiredMode = NOT_REQUIRED, nullable = true)
        String mapLink,

        @Schema(description = "공개용 연락처. 없으면 null", requiredMode = NOT_REQUIRED, nullable = true)
        String publicContact,

        @Schema(description = "만 이 나이 이상만. 0이면 제한 없음", example = "15", requiredMode = REQUIRED)
        int minimumAge,

        @Schema(description = "한 번에 고를 수 있는 매수", example = "4", requiredMode = REQUIRED)
        int maxSeatsPerSelection,

        @Schema(description = "회차 방식. 아직 고르지 않은 작성 중 행사의 미리보기면 null", requiredMode = NOT_REQUIRED, nullable = true)
        SessionModeCode sessionMode,

        @Schema(description = "종일형의 기본 운영 시간. 회차형이면 null", requiredMode = NOT_REQUIRED, nullable = true)
        OperatingHoursResponse defaultOperatingHours,

        @ArraySchema(arraySchema = @Schema(description = "회차 — 날짜와 시각 차례", requiredMode = REQUIRED))
        List<PublicSession> sessions,

        @ArraySchema(arraySchema = @Schema(description = "구역마다의 가격 안내. 끝났거나 취소된 행사는 비어 있다", requiredMode = REQUIRED))
        List<PublicZonePrice> zones,

        @ArraySchema(arraySchema = @Schema(description = "지금 파는 묶음권", requiredMode = REQUIRED))
        List<PublicBundle> bundles,

        @ArraySchema(arraySchema = @Schema(description = "취소 공제 구간 — 관람일이 가까운 것부터", requiredMode = REQUIRED))
        List<PublicCancellationFeeTier> cancellationFeeTiers,

        @Schema(description = "주최자 id. 주최자 페이지의 주소다", example = "12", requiredMode = REQUIRED)
        long organizerId,

        @Schema(description = "주최자명", example = "극단 열두달", requiredMode = REQUIRED)
        String organizerName,

        @Schema(description = "주최자가 활동을 끝냈는지 — 닫힌 주최자면 true", requiredMode = REQUIRED)
        boolean organizerClosed,

        @Schema(description = "주최자 페이지에 보이는 지난 행사 수", example = "6", requiredMode = REQUIRED)
        int organizerPastEventCount,

        @Schema(description = "사업자 주최자의 판매자 정보. 비사업자면 null — 화면은 비사업자 안내 문구를 보인다", requiredMode = NOT_REQUIRED, nullable = true)
        PublicBusiness business) {

    static PublicEventResponse from(PublicEventResult result) {
        EventBasicInformation information = result.information();
        return new PublicEventResponse(koreanTimeOf(result.now()), result.preview(), EventStatusCode.from(result.status()),
                koreanTimeOf(result.bookingOpensAt()), result.pauseReason(), result.endedOn(), result.publicAddress(), information.title().value(),
                EventTypeCode.from(information.type()),
                information.category().isOther() ? information.category().genreName().value() : information.category().categoryName(),
                result.posterUrl(), information.introduction(), information.venue().name(), information.venue().address(),
                information.venueDetails(), information.mapLink() == null ? null : information.mapLink().value(),
                information.publicContact() == null ? null : information.publicContact().value(), result.minimumAge(),
                result.maxSeatsPerSelection(), result.sessionMode() == null ? null : SessionModeCode.from(result.sessionMode()),
                hoursOf(result.defaultOperatingHours()), result.sessions().stream().map(PublicSession::from).toList(),
                result.zones().stream().map(PublicZonePrice::from).toList(), result.bundles().stream().map(PublicBundle::from).toList(),
                result.cancellationFeeTiers().stream().map(PublicCancellationFeeTier::from).toList(), result.organizerId(), result.organizerName(),
                result.organizerClosed(), result.organizerPastEvents(), result.business() == null ? null : PublicBusiness.from(result.business()));
    }

    private static OffsetDateTime koreanTimeOf(Instant instant) {
        return instant == null ? null : instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    private static OperatingHoursResponse hoursOf(OperatingHours hours) {
        return hours == null ? null : new OperatingHoursResponse(hours.openTime(), hours.closeTime(), hours.lastEntryTime());
    }

    /** 회차의 상태 — 예매 가능 · 예매 마감 · 끝남 · 취소. */
    public enum PublicSessionStatus {

        ON_SALE,
        SALES_CLOSED,
        ENDED,
        CANCELLED;

        static PublicSessionStatus from(SessionStatus status) {
            return switch (status) {
                case ON_SALE -> ON_SALE;
                case SALES_CLOSED -> SALES_CLOSED;
                case ENDED -> ENDED;
            };
        }
    }

    /** 잔여 표시 — 매진 임박 · 매진. */
    public enum PublicRemainingBadge {

        ALMOST_SOLD_OUT,
        SOLD_OUT;

        static PublicRemainingBadge from(RemainingSeatsBadge badge) {
            return switch (badge) {
                case ALMOST_SOLD_OUT -> ALMOST_SOLD_OUT;
                case SOLD_OUT -> SOLD_OUT;
                case NONE -> null;
            };
        }
    }

    /** 조기예매 임박 단계 — 표시 없음 · 얼마 남지 않음 · 마감 임박. */
    public enum PublicEarlyBirdUrgency {

        NONE,
        RUNNING_LOW,
        ALMOST_GONE;

        static PublicEarlyBirdUrgency from(EarlyBirdUrgency urgency) {
            return switch (urgency) {
                case NONE -> NONE;
                case RUNNING_LOW -> RUNNING_LOW;
                case ALMOST_GONE -> ALMOST_GONE;
            };
        }
    }

    @Schema(description = "회차")
    public record PublicSession(
            @Schema(description = "회차 id", example = "101", requiredMode = REQUIRED)
            long sessionId,

            @Schema(description = "날짜", example = "2026-03-14", requiredMode = REQUIRED)
            LocalDate date,

            @Schema(description = "회차형의 시작 시각. 종일형이면 null", example = "19:30", type = "string", pattern = "^([01][0-9]|2[0-3]):[0-5][0-9]$", requiredMode = NOT_REQUIRED, nullable = true)
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
            LocalTime startTime,

            @Schema(description = "회차형의 종료 시각. 비워 두었거나 종일형이면 null", example = "21:30", type = "string", pattern = "^([01][0-9]|2[0-3]):[0-5][0-9]$", requiredMode = NOT_REQUIRED, nullable = true)
            @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "HH:mm")
            LocalTime endTime,

            @Schema(description = "종일형의 그날 운영 시간. 회차형이면 null", requiredMode = NOT_REQUIRED, nullable = true)
            OperatingHoursResponse operatingHours,

            @Schema(description = "출연. 없으면 null", example = "김배우 · 박배우", requiredMode = NOT_REQUIRED, nullable = true)
            String performers,

            @Schema(description = "회차 상태", requiredMode = REQUIRED)
            PublicSessionStatus status,

            @Schema(description = "모든 구역의 잔여를 더한 것. 예매를 열기 전이거나 고를 수 없는 회차면 null", example = "42", requiredMode = NOT_REQUIRED, nullable = true)
            Integer remaining,

            @Schema(description = "잔여 표시. 없으면 null", requiredMode = NOT_REQUIRED, nullable = true)
            PublicRemainingBadge badge,

            @ArraySchema(arraySchema = @Schema(description = "구역마다의 이 회차 가격과 잔여. 고를 수 없는 회차는 비어 있다", requiredMode = REQUIRED))
            List<PublicSessionZone> zones) {

        public static PublicSession from(PublicEventResult.Session session) {
            return new PublicSession(session.sessionId(), session.date(), session.startTime(), session.endTime(), hoursOf(session.operatingHours()),
                    session.performers(), session.cancelled() ? PublicSessionStatus.CANCELLED : PublicSessionStatus.from(session.status()),
                    session.remaining(), PublicRemainingBadge.from(session.badge()), session.zones().stream().map(PublicSessionZone::from).toList());
        }
    }

    @Schema(description = "한 회차 한 구역의 가격과 잔여")
    public record PublicSessionZone(
            @Schema(description = "구역 id", example = "31", requiredMode = REQUIRED)
            long zoneId,

            @Schema(description = "회차 가격 조정을 반영한 정가", example = "66000", requiredMode = REQUIRED)
            long regularPrice,

            @Schema(description = "지금 조기예매를 반영한 가격", example = "56100", requiredMode = REQUIRED)
            long currentPrice,

            @Schema(description = "잔여. 예매를 열기 전이면 null", example = "12", requiredMode = NOT_REQUIRED, nullable = true)
            Integer remaining) {

        static PublicSessionZone from(PublicEventResult.SessionZone zone) {
            return new PublicSessionZone(zone.zoneId(), zone.regularPrice(), zone.currentPrice(), zone.remaining());
        }
    }

    @Schema(description = "구역마다의 가격 안내")
    public record PublicZonePrice(
            @Schema(description = "구역 id", example = "31", requiredMode = REQUIRED)
            long zoneId,

            @Schema(description = "지정형 · 수량형", requiredMode = REQUIRED)
            ZoneKindCode kind,

            @Schema(description = "구역 이름", example = "R석", requiredMode = REQUIRED)
            String name,

            @Schema(description = "구역 색", example = "#8E4EC6", requiredMode = REQUIRED)
            String color,

            @Schema(description = "회차 가운데 가장 낮은 정가", example = "66000", requiredMode = REQUIRED)
            long lowestPrice,

            @Schema(description = "회차 가운데 가장 높은 정가", example = "77000", requiredMode = REQUIRED)
            long highestPrice,

            @Schema(description = "지금 조기예매로 살 수 있는 가장 낮은 가격. 조기예매가 없으면 null", example = "56100", requiredMode = NOT_REQUIRED, nullable = true)
            Long earlyBirdPrice,

            @Schema(description = "조기예매의 임박 단계. 남은 몫의 숫자는 싣지 않는다. 조기예매가 없으면 null", requiredMode = NOT_REQUIRED, nullable = true)
            PublicEarlyBirdUrgency earlyBirdUrgency) {

        static PublicZonePrice from(PublicEventResult.ZonePrice zone) {
            return new PublicZonePrice(zone.zoneId(), ZoneKindCode.from(zone.kind()), zone.name(), zone.color(), zone.lowestPrice(),
                    zone.highestPrice(), zone.earlyBirdPrice(),
                    zone.earlyBirdUrgency() == null ? null : PublicEarlyBirdUrgency.from(zone.earlyBirdUrgency()));
        }
    }

    @Schema(description = "묶음권")
    public record PublicBundle(
            @Schema(description = "묶음권 상품 id", example = "5", requiredMode = REQUIRED)
            long bundleProductId,

            @Schema(description = "이름", example = "3일권", requiredMode = REQUIRED)
            String name,

            @ArraySchema(arraySchema = @Schema(description = "묶은 날짜 — 차례대로", requiredMode = REQUIRED))
            List<LocalDate> dates,

            @ArraySchema(arraySchema = @Schema(description = "이 묶음권을 파는 구역 id", requiredMode = REQUIRED))
            List<Long> zoneIds,

            @Schema(description = "할인율(%)", example = "10", requiredMode = REQUIRED)
            int discountRate,

            @Schema(description = "지금 살 수 있는 가장 싼 조합의 가격. 살 수 있는 조합이 없으면 null", example = "108000", requiredMode = NOT_REQUIRED, nullable = true)
            Long startingPrice) {

        static PublicBundle from(PublicEventResult.Bundle bundle) {
            return new PublicBundle(bundle.bundleProductId(), bundle.name(), bundle.dates(), bundle.zoneIds(), bundle.discountRate(),
                    bundle.startingPrice());
        }
    }

    @Schema(description = "취소 공제 구간 — 다음 구간이 시작하기 전날까지 이어진다")
    public record PublicCancellationFeeTier(
            @Schema(description = "관람일 며칠 전부터인지. 0이면 관람일 당일", example = "7", requiredMode = REQUIRED)
            int fromDaysBefore,

            @Schema(description = "공제율(%)", example = "10", requiredMode = REQUIRED)
            int deductionRate) {

        static PublicCancellationFeeTier from(CancellationFeeTier tier) {
            return new PublicCancellationFeeTier(tier.fromDaysBefore(), tier.deductionRate().value());
        }
    }

    @Schema(description = "사업자 판매자 정보 (docs/01 \"통신판매중개자 의무\")")
    public record PublicBusiness(
            @Schema(description = "상호", example = "새벽컴퍼니", requiredMode = REQUIRED)
            String tradeName,

            @Schema(description = "대표자", example = "박정훈", requiredMode = REQUIRED)
            String representativeName,

            @Schema(description = "사업장 주소", example = "서울특별시 종로구 대학로 1", requiredMode = REQUIRED)
            String address,

            @Schema(description = "사업장 전화번호", example = "02-1234-5678", requiredMode = REQUIRED)
            String phoneNumber,

            @Schema(description = "사업자등록번호", example = "123-45-67890", requiredMode = REQUIRED)
            String registrationNumber) {

        static PublicBusiness from(BusinessInformation business) {
            return new PublicBusiness(business.tradeName(), business.representativeName(), business.businessAddress(),
                    business.businessPhoneNumber().value(), business.registrationNumber().formatted());
        }
    }
}
