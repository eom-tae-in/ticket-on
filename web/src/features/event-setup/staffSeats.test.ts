import { describe, expect, it } from "vitest";
import type { SessionStaffSeats } from "./eventSetupApi";
import { exclusionOf } from "./staffSeats";

const session = (sessionId: number, excludedSeatIds: number[]): SessionStaffSeats => ({
  sessionId,
  date: "2027-05-08",
  excludedSeatIds,
  invitedSeatIds: [],
  notExcludableSeatIds: [],
  quantityZones: [],
});

describe("회차의 판매 제외 좌석", () => {
  const sessions = [session(1, [31, 32]), session(2, [32])];

  it("전 회차에서는 한 회차에서라도 뺀 좌석과 모두에서 뺀 좌석을 나눈다", () => {
    expect(exclusionOf(sessions, "all")).toEqual({ excluded: new Set([31, 32]), excludedInAll: new Set([32]) });
  });

  it("한 회차를 고르면 그 회차만 본다", () => {
    expect(exclusionOf(sessions, 1)).toEqual({ excluded: new Set([31, 32]), excludedInAll: new Set([31, 32]) });
  });

  it("회차가 없으면 비어 있다", () => {
    expect(exclusionOf([], "all")).toEqual({ excluded: new Set(), excludedInAll: new Set() });
  });
});
