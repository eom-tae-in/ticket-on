import { describe, expect, it } from "vitest";
import type { ReassignedGroup } from "@/shared/event/ReassignmentTable";
import { moveTo, proposedSeating, withSeating } from "./reassignment";

const group = (sessionId: number, ticketId: number, newSeatId: number): ReassignedGroup => ({
  invitation: false,
  number: "...0091",
  sessionId,
  session: { date: "2026-03-15", startTime: "19:30" },
  zoneName: "R석",
  seats: [{ ticketId, oldSeat: "4열 5번", newSeatId, newSeat: `1열 ${newSeatId}번` }],
});
const ZONES = [{ zoneName: "R석", seats: [1, 2, 3].map((seatId) => ({ seatId, label: `1열 ${seatId}번` })) }];

describe("재배정 조정", () => {
  const groups = [group(10, 101, 1), group(10, 102, 2), group(20, 201, 3)];

  it("빈자리로는 옮기고, 같은 회차에 앉은 분이 있으면 맞바꾼다", () => {
    const seating = moveTo(groups, proposedSeating(groups), 101, 2);

    expect([...seating]).toEqual([
      [101, 2],
      [102, 1],
      [201, 3],
    ]);
    // 다른 회차에 앉은 분은 상관없다
    expect(moveTo(groups, seating, 101, 3).get(201)).toBe(3);
  });

  it("조정한 자리의 이름을 표에 보인다", () => {
    const [first] = withSeating(groups, moveTo(groups, proposedSeating(groups), 101, 3), ZONES);

    expect(first.seats[0]).toMatchObject({ newSeatId: 3, newSeat: "1열 3번" });
  });
});
