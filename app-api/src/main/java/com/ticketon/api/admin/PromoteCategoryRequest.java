package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.event.EventCategoryNameRule;
import com.ticketon.api.event.EventTypeCode;
import com.ticketon.api.validation.FilledText;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** 카테고리 승격 요청. */
@Schema(description = "카테고리 승격")
public record PromoteCategoryRequest(
        @Schema(description = "유형", requiredMode = REQUIRED)
        @NotNull(message = "유형을 선택해 주세요.")
        EventTypeCode type,

        @Schema(description = "새 카테고리 이름. 적은 장르를 다듬어 써도 된다", example = "낭독극", requiredMode = REQUIRED)
        @FilledText(message = "카테고리 이름을 입력해 주세요.")
        @EventCategoryNameRule(message = "카테고리 이름은 20자까지 적을 수 있습니다.")
        @Pattern(regexp = "(?!\\s*기타\\s*$).*", message = "'기타'는 카테고리 이름으로 쓸 수 없습니다.")
        String name) {
}
