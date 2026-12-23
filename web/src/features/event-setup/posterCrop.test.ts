import { describe, expect, it } from "vitest";
import { cropArea, keepCovered, WHOLE_VIEW } from "./posterCrop";

describe("포스터 자르기", () => {
  it("가로로 긴 그림은 높이를 다 쓰고 가운데를 3:4로 자른다", () => {
    expect(cropArea(WHOLE_VIEW, { width: 1200, height: 800 })).toEqual({ x: 300, y: 0, width: 600, height: 800 });
  });

  it("세로로 긴 그림은 너비를 다 쓴다", () => {
    expect(cropArea(WHOLE_VIEW, { width: 600, height: 1200 })).toEqual({ x: 0, y: 200, width: 600, height: 800 });
  });

  it("끝까지 옮겨도 그림 밖이 들어오지 않는다", () => {
    const image = { width: 1200, height: 800 };
    const view = keepCovered({ zoom: 0.5, offsetX: 9, offsetY: -9 }, image);

    expect(view).toEqual({ zoom: 1, offsetX: 0.5, offsetY: 0 });
    expect(cropArea(view, image).x).toBeCloseTo(0);
  });
});
