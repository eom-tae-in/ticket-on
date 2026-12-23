import { describe, expect, it } from "vitest";
import { formatLead, toBookingForm, toBookingSettings } from "./bookingForm";
import type { SavedBookingSettings } from "./eventSetupApi";

const SAVED: SavedBookingSettings = {
  visibility: "PUBLIC",
  passwordSet: false,
  bookingOpensAt: "2026-09-01T10:00:00+09:00",
  bookingCloseLeadMinutes: 60,
  checkinOpenLeadMinutes: 60,
  maxSeatsPerSelection: 4,
  sessionChoice: "NONE",
  reentryAllowed: false,
  cancellationFeeTiers: [{ fromDaysBefore: 0, deductionRatePercent: 90 }],
  cancellationPolicyStandard: false,
};

describe("판매 설정 칸", () => {
  it("예매 오픈은 한국 시각으로 보내고, 제한이 없으면 1인 총 매수를 비운다", () => {
    const sent = toBookingSettings(toBookingForm(SAVED));

    expect(sent.bookingOpensAt).toBe("2026-09-01T10:00:00+09:00");
    expect(sent.ticketsPerPersonLimit).toBeUndefined();
  });

  it("암호 보호를 풀면 적어 둔 암호를 보내지 않는다", () => {
    const form = { ...toBookingForm(SAVED), newPassword: "달빛" };

    expect(toBookingSettings(form).newPassword).toBeNull();
    expect(toBookingSettings({ ...form, visibility: "PASSWORD_PROTECTED" }).newPassword).toBe("달빛");
  });

  it.each([
    [0, "시작할 때"],
    [30, "30분 전"],
    [60, "1시간 전"],
    [90, "1시간 30분 전"],
  ])("%d분은 %s", (minutes, text) => {
    expect(formatLead(minutes)).toBe(text);
  });
});
