import { describe, expect, it } from "vitest";
import { describeSeatLimit } from "./seatLimit";

describe("한 번에 고를 수 있는 좌석", () => {
  it("전체에서 차지하는 비율을 정수로 보인다", () => {
    expect(describeSeatLimit(4, 98)).toEqual({ text: "전체 98석의 4%입니다", warning: false });
    expect(describeSeatLimit(1, 500).text).toBe("전체 500석의 1% 미만입니다");
  });

  it("8석이나 전체의 10%를 넘으면 알린다", () => {
    expect(describeSeatLimit(8, 50).warning).toBe(true);
    expect(describeSeatLimit(8, 80).warning).toBe(false);
    expect(describeSeatLimit(9, 1000).warning).toBe(true);
  });
});
