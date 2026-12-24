import { describe, expect, it } from "vitest";
import { longSessionsText, sessionsText, type TicketSession } from "./ticketSessions";

const session = (date: string, startTime?: string): TicketSession => ({ date, startTime, forfeited: false, cancelled: false });

describe("티켓의 회차 글자", () => {
  it("회차가 하나면 날짜와 시각이다. 종일형은 날짜만이다", () => {
    expect(sessionsText([session("2026-03-15", "19:30")])).toBe("3/15 (일) 19:30");
    expect(sessionsText([session("2026-03-15")])).toBe("3/15 (일)");
    expect(longSessionsText([session("2026-03-15", "19:30")])).toBe("3월 15일 (일) 19:30");
  });

  it("여러 날이면 기간이고, 하루에 여러 회차면 시각을 늘어놓는다", () => {
    const threeDays = [session("2026-08-28"), session("2026-08-29"), session("2026-08-30")];
    expect(sessionsText(threeDays)).toBe("8/28 (금) – 8/30 (일)");
    expect(longSessionsText(threeDays)).toBe("8월 28일 (금) – 8월 30일 (일)");
    expect(sessionsText([session("2026-08-28", "14:00"), session("2026-08-28", "19:00")])).toBe("8/28 (금) 14:00, 19:00");
  });
});
