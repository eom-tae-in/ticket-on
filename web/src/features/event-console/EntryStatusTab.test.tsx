import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { getEventWizard, getSchedule, type EventSchedule, type EventWizard } from "@/shared/event/organizerEventApi";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { EntryStatusTab } from "./EntryStatusTab";
import { getEntryStatus, type EntryStatus } from "./eventConsoleApi";

vi.mock("./eventConsoleApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./eventConsoleApi")>()),
  getEntryStatus: vi.fn(),
}));

vi.mock("@/shared/event/organizerEventApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/event/organizerEventApi")>()),
  getEventWizard: vi.fn(),
  getSchedule: vi.fn(),
}));

const EVENT = { organizerId: 12, eventId: 7 };
const WIZARD = {
  eventId: 7,
  status: "SALES_CLOSED",
  basicInformation: { title: "늦여름 페스티벌 2026", venueName: "한강공원" },
  bookingSettings: {},
} as EventWizard;
const SCHEDULE = { dates: [] } as unknown as EventSchedule;
const STATUS: EntryStatus = {
  sessions: [
    { sessionId: 30, date: "2026-08-28", dayNumber: 1 },
    { sessionId: 31, date: "2026-08-29", dayNumber: 2 },
  ],
  countedAt: "2026-08-29T13:40:00+09:00",
  selected: {
    sessionId: 31,
    enteredCount: 655,
    bookedTicketCount: 766,
    bookedEnteredCount: 640,
    bookedEntryRatePercent: 83,
    invitedTicketCount: 20,
    invitedEnteredCount: 15,
    ticketlessHeadCount: 3,
    ticketlessEntryCount: 2,
    forcedCount: 1,
    entrances: [{ entranceId: 1, name: "정문", enteredCount: 655 }],
    timelineIntervalMinutes: 30,
    timeline: [{ startsAt: "2026-08-29T12:00:00+09:00", enteredCount: 655 }],
    forcedEntries: [{ enteredAt: "2026-08-29T12:41:00+09:00", entranceName: "정문", ticketLabel: "12열 7번" }],
    ticketlessEntries: [
      { enteredAt: "2026-08-29T12:14:00+09:00", entranceName: "정문", headCount: 1, reason: "폰이 꺼짐", staffNickname: "여름밤산책" },
    ],
    recordsDeleted: false,
  },
};

describe("입장 현황", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(getEventWizard).mockResolvedValue(WIZARD);
    vi.mocked(getSchedule).mockResolvedValue(SCHEDULE);
    vi.mocked(getEntryStatus).mockResolvedValue(STATUS);
  });

  it("예매 티켓의 입장률과 초대권을 나눠 보이고, 회차를 바꿔 본다", async () => {
    renderWithQuery(<EntryStatusTab event={EVENT} />);

    expect(await screen.findByText("판매 종료 · 8/29 (토) 2일차 · 13:40 기준")).toBeVisible();
    expect(await screen.findByText("예매 티켓 766장 중 640장 (83%) · 초대권 20장 중 15장")).toBeVisible();
    expect(within(screen.getByRole("table", { name: "강제 통과" })).getAllByRole("row")[1]).toHaveTextContent("12:41정문12열 7번");
    expect(within(screen.getByRole("table", { name: "티켓 없이 입장" })).getAllByRole("row")[1]).toHaveTextContent("여름밤산책");

    await userEvent.selectOptions(screen.getByLabelText("회차"), "30");
    expect(getEntryStatus).toHaveBeenLastCalledWith(EVENT, 30);
  });

  it("30일이 지나 기록을 지운 행사는 숫자만 보인다", async () => {
    vi.mocked(getEntryStatus).mockResolvedValue({
      ...STATUS,
      selected: { ...STATUS.selected!, recordsDeleted: true, forcedEntries: [], ticketlessEntries: [] },
    });
    renderWithQuery(<EntryStatusTab event={EVENT} />);

    expect(await screen.findByText("행사가 끝나고 30일이 지나 목록은 지워지고 숫자만 남았습니다.")).toBeVisible();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
  });

  it("작성 중인 행사는 판매를 시작한 뒤부터 볼 수 있다고 알린다", async () => {
    vi.mocked(getEventWizard).mockResolvedValue({ ...WIZARD, status: "DRAFT" });
    renderWithQuery(<EntryStatusTab event={EVENT} />);

    expect(await screen.findByText("판매를 시작한 뒤부터 볼 수 있습니다")).toBeVisible();
  });
});
