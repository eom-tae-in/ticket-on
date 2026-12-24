package com.ticketon.api.eventchange;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.domain.event.Venue;
import com.ticketon.domain.eventchange.VenueMove;
import io.swagger.v3.oas.annotations.media.Schema;

/** 바꾸는 장소. */
@Schema(description = "바꾸는 장소")
public record VenueMoveResponse(
        @Schema(description = "신청할 때의 장소", requiredMode = REQUIRED)
        VenueResponse before,
        @Schema(description = "새 장소", requiredMode = REQUIRED)
        VenueResponse after,
        @Schema(description = "새 장소의 상세 안내", example = "지하 1층", nullable = true)
        String venueDetails,
        @Schema(description = "새 장소의 지도 링크", example = "https://map.example/place/12", nullable = true)
        String mapLink) {

    public static VenueMoveResponse from(VenueMove move) {
        return new VenueMoveResponse(VenueResponse.from(move.before()), VenueResponse.from(move.after()), move.venueDetails(),
                move.mapLink() == null ? null : move.mapLink().value());
    }

    /** 장소. */
    @Schema(name = "VenueNameAndAddress", description = "장소")
    public record VenueResponse(
            @Schema(description = "공연장 이름", example = "소극장 물결", requiredMode = REQUIRED)
            String name,
            @Schema(description = "주소", example = "서울특별시 종로구 대학로 12", requiredMode = REQUIRED)
            String address) {

        static VenueResponse from(Venue venue) {
            return new VenueResponse(venue.name(), venue.address());
        }
    }
}
