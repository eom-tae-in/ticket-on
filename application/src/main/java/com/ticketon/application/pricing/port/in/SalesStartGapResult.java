package com.ticketon.application.pricing.port.in;

import com.ticketon.domain.event.EventWizardStep;
import com.ticketon.domain.pricing.SalesStartGap;
import com.ticketon.domain.pricing.SalesStartRequirement;
import java.util.List;
import java.util.Objects;

/**
 * 판매를 시작하기에 빠진 것 하나.
 *
 * @param requirement 갖추지 못한 것
 * @param step        고치러 갈 위저드 단계
 * @param guidance    주최자에게 보여 줄 안내
 * @param names       문제가 있는 구역 · 묶음권의 이름. 행사 전체의 문제면 비어 있다
 */
public record SalesStartGapResult(SalesStartRequirement requirement, EventWizardStep step, String guidance, List<String> names) {

    public SalesStartGapResult {
        Objects.requireNonNull(requirement, "requirement");
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(guidance, "guidance");
        names = List.copyOf(names);
    }

    public static SalesStartGapResult of(SalesStartGap gap) {
        return new SalesStartGapResult(gap.requirement(), gap.requirement().step(), gap.requirement().guidance(), gap.names());
    }
}
