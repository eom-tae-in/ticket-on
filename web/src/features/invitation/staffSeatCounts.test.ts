import { expect, it } from "vitest";
import { countStaffSeats } from "./staffSeatCounts";

it("관계자석과 남은 수를 회차마다 더하고, 마감 뒤 초대에 쓴 일반 좌석은 세지 않는다", () => {
  const session = { sessionId: 1, date: "2027-05-08", notExcludableSeatIds: [] };
  const counts = countStaffSeats([
    { ...session, excludedSeatIds: [1, 2, 3], invitedSeatIds: [3, 99], quantityZones: [] },
    { ...session, excludedSeatIds: [], invitedSeatIds: [], quantityZones: [{ zoneId: 31, staffReservedCount: 10, invitedCount: 4, remaining: 90 }] },
  ]);
  expect(counts).toEqual({ staff: 13, remaining: 8 });
});
