package com.ticketon.domain.pricing;

import java.util.List;
import java.util.Objects;

/**
 * 판매를 시작하기에 빠진 것 하나.
 *
 * @param requirement 갖추지 못한 것
 * @param names       문제가 있는 구역 · 묶음권의 이름. 행사 전체의 문제면 비어 있다
 */
public record SalesStartGap(SalesStartRequirement requirement, List<String> names) {

    public SalesStartGap {
        Objects.requireNonNull(requirement, "requirement");
        names = List.copyOf(names);
    }
}
