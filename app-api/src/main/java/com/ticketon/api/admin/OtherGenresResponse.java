package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.EventTypeCode;
import com.ticketon.application.admin.query.OtherGenre;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

/** 주최자가 "기타"에 적은 장르({@link OtherGenre}). */
@Schema(description = "주최자가 기타에 적은 장르 — 정식 카테고리가 된 이름은 뺀다")
public record OtherGenresResponse(
        @ArraySchema(arraySchema = @Schema(description = "많이 쓴 것부터", requiredMode = REQUIRED))
        List<OtherGenreItem> genres) {

    static OtherGenresResponse from(List<OtherGenre> genres) {
        return new OtherGenresResponse(genres.stream().map(genre -> new OtherGenreItem(EventTypeCode.from(genre.type()), genre.name(),
                genre.events(), KoreanTime.toDate(genre.lastUsedAt()))).toList());
    }

    /** 장르 하나. */
    @Schema(description = "기타에 적은 장르 하나")
    public record OtherGenreItem(
            @Schema(description = "유형", requiredMode = REQUIRED)
            EventTypeCode type,

            @Schema(description = "적은 장르", example = "낭독극", requiredMode = REQUIRED)
            String name,

            @Schema(description = "쓴 행사 수", example = "9", requiredMode = REQUIRED)
            int events,

            @Schema(description = "그 행사들을 마지막으로 고친 날", requiredMode = REQUIRED)
            LocalDate lastUsedOn) {
    }
}
