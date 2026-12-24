import { describe, expect, it } from "vitest";
import { isScanned, longSessionsText, sessionNotes, sessionsText, type EntrySession } from "./ticketSessions";

const session = (date: string, startTime?: string): EntrySession => ({ date, startTime, forfeited: false, cancelled: false, entered: false });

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

  it("하루짜리는 입장했으면 찍은 표고, 묶음권은 오늘 입장했어야 찍은 표다", () => {
    const entered = (date: string) => ({ ...session(date), entered: true });
    expect(isScanned([entered("2026-08-28")], "2026-08-29")).toBe(true);
    expect(isScanned([entered("2026-08-28"), session("2026-08-29")], "2026-08-29")).toBe(false);
    expect(isScanned([entered("2026-08-28"), entered("2026-08-29")], "2026-08-29")).toBe(true);
  });

  it("묶음권은 날마다 입장 완료, 포기, 취소됨을 적는다", () => {
    const days = [{ ...session("2026-08-28"), entered: true }, { ...session("2026-08-29"), forfeited: true }, session("2026-08-30")];
    expect(sessionNotes(days).map(({ text }) => text)).toEqual(["8/28 입장 완료", "8/29 포기"]);
  });
});
