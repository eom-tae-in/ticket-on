import { expect, it } from "vitest";
import { cancellationPeriods } from "./cancellationPeriods";

const tier = (fromDaysBefore: number, deductionRate: number) => ({ fromDaysBefore, deductionRate });

it("기준표를 먼 날부터 읽는 글로 바꾼다", () => {
  expect(cancellationPeriods([tier(0, 90), tier(1, 30), tier(3, 20), tier(7, 10), tier(10, 0)])).toEqual([
    { period: "관람일 10일 전까지", deductionRate: 0 },
    { period: "9~7일 전", deductionRate: 10 },
    { period: "6~3일 전", deductionRate: 20 },
    { period: "2~1일 전", deductionRate: 30 },
    { period: "당일 (시작 전)", deductionRate: 90 },
  ]);
});

it("주최자가 줄인 구간도 빈 날 없이 이어진다", () => {
  expect(cancellationPeriods([tier(0, 50), tier(3, 0)]).map((each) => each.period)).toEqual(["관람일 3일 전까지", "2일 전 ~ 당일 (시작 전)"]);
  expect(cancellationPeriods([tier(0, 90), tier(1, 30), tier(2, 0)]).map((each) => each.period)).toEqual([
    "관람일 2일 전까지",
    "1일 전",
    "당일 (시작 전)",
  ]);
  expect(cancellationPeriods([tier(0, 0)]).map((each) => each.period)).toEqual(["관람 시작 전까지"]);
});
