package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.pricing.port.in.SalesStartGapResult;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 판매를 시작하기에 빠진 것 하나.
 *
 * @param requirement 갖추지 못한 것
 * @param step        고치러 갈 단계
 * @param stepNumber  그 단계의 번호
 * @param message     안내 문구
 * @param names       문제가 있는 구역 · 묶음권의 이름
 */
@Schema(description = "판매를 시작하기에 빠진 것")
public record SalesStartGapResponse(
        @Schema(description = "갖추지 못한 것", requiredMode = REQUIRED)
        SalesStartRequirementCode requirement,

        @Schema(description = "고치러 갈 위저드 단계", requiredMode = REQUIRED)
        EventWizardStepCode step,

        @Schema(description = "그 단계의 번호", example = "4", requiredMode = REQUIRED)
        int stepNumber,

        @Schema(description = "주최자에게 보여 줄 안내", example = "포스터를 올려 주세요.", requiredMode = REQUIRED)
        String message,

        @ArraySchema(arraySchema = @Schema(description = "문제가 있는 구역 · 묶음권의 이름. 행사 전체의 문제면 비어 있다", requiredMode = REQUIRED),
                schema = @Schema(example = "테이블석"))
        List<String> names) {

    static SalesStartGapResponse from(SalesStartGapResult result) {
        return new SalesStartGapResponse(SalesStartRequirementCode.from(result.requirement()), EventWizardStepCode.from(result.step()),
                result.step().number(), result.guidance(), result.names());
    }
}
