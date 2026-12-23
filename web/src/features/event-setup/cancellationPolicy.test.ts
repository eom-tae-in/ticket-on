import { describe, expect, it } from "vitest";
import { rateAt, selectableRates } from "./cancellationPolicy";

describe("취소 규정", () => {
  it("합쳐진 구간에서도 그날의 공제율을 찾는다", () => {
    const tiers = [
      { fromDaysBefore: 10, deductionRatePercent: 0 },
      { fromDaysBefore: 3, deductionRatePercent: 10 },
      { fromDaysBefore: 0, deductionRatePercent: 90 },
    ];

    expect([10, 7, 3, 1, 0].map((days) => rateAt(tiers, days))).toEqual([0, 10, 10, 90, 90]);
  });

  it("기준보다 많이 떼는 비율은 고를 수 없다", () => {
    expect(selectableRates(20)).toEqual([20, 15, 10, 5, 0]);
    expect(selectableRates(0)).toEqual([0]);
  });
});
