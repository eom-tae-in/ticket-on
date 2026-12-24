import type { SessionStaffSeats } from "./eventSetupApi";

/** 관계자석을 볼 회차. 전 회차이거나 한 회차다 */
export type StaffSession = number | "all";

export type SeatExclusion = {
  /** 고른 회차 중 한 회차에서라도 판매 제외한 좌석 */
  excluded: ReadonlySet<number>;
  /** 고른 회차 모두에서 판매 제외한 좌석 */
  excludedInAll: ReadonlySet<number>;
};

/** 고른 회차의 판매 제외 좌석 */
export function exclusionOf(sessions: readonly SessionStaffSeats[], chosen: StaffSession): SeatExclusion {
  const seatIds = sessions.filter(({ sessionId }) => chosen === "all" || sessionId === chosen).map((session) => session.excludedSeatIds);
  const [first = [], ...rest] = seatIds.map((ids) => new Set(ids));
  return {
    excluded: new Set(seatIds.flat()),
    excludedInAll: new Set([...first].filter((seatId) => rest.every((ids) => ids.has(seatId)))),
  };
}
