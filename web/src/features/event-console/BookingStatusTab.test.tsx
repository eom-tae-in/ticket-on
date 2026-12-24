import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { getEventWizard, getSchedule, type EventSchedule, type EventWizard } from "@/shared/event/organizerEventApi";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { BookingStatusTab } from "./BookingStatusTab";
import {
  getBookingStatus,
  getEventSales,
  getPendingChanges,
  pauseSales,
  resumeSales,
  withdrawChange,
  type BookingStatus,
  type EventSales,
  type SessionSales,
} from "./eventConsoleApi";

vi.mock("./eventConsoleApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./eventConsoleApi")>()),
  getBookingStatus: vi.fn(),
  getEventSales: vi.fn(),
  getPendingChanges: vi.fn(),
  withdrawChange: vi.fn(),
  pauseSales: vi.fn(),
  resumeSales: vi.fn(),
}));
vi.mock("@/shared/event/organizerEventApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/event/organizerEventApi")>()),
  getEventWizard: vi.fn(),
  getSchedule: vi.fn(),
}));

vi.mock("@/shared/organizer/useIsOwner", () => ({ useIsOwner: () => true }));

const EVENT = { organizerId: 12, eventId: 7 };
const WIZARD = {
  eventId: 7,
  status: "ON_SALE",
  basicInformation: { title: "열두달 정기공연", venueName: "대학로 소극장" },
  bookingSettings: {},
} as EventWizard;
const SEATS = { soldCount: 81, sellableCount: 94, remainingCount: 13, invitedCount: 6, withheldCount: 6 };
const ENDED: SessionSales = {
  sessionId: 30,
  date: "2026-03-10",
  startTime: "19:30",
  dayNumber: 1,
  performers: "김배우 · 박배우",
  state: "ENDED",
  seats: SEATS,
  zones: [{ zoneId: 1, name: "R석", color: "#7c3aed", seats: { ...SEATS, soldCount: 20, sellableCount: 24 } }],
  enteredCount: 84,
  ticketsToEnterCount: 87,
};
const STATUS: BookingStatus = {
  seats: { soldCount: 702, sellableCount: 846, remainingCount: 144, invitedCount: 28, withheldCount: 54 },
  soldTodayCount: 14,
  netSalesWon: 26_560_000,
  refundedWon: 1_240_000,
  zones: [{ zoneId: 1, name: "R석", color: "#7c3aed", seats: { ...SEATS, soldCount: 300, sellableCount: 400 } }],
  sessions: [ENDED, { ...ENDED, sessionId: 31, date: "2026-03-12", state: "SOLD_OUT", enteredCount: 0 }],
  earlyBirds: [
    {
      earlyBirdId: 1,
      discount: { method: "RATE", value: 20 },
      startsAt: "2026-02-01T00:00:00+09:00",
      endsAt: "2026-02-08T00:00:00+09:00",
      status: "SOLD_OUT",
      quantity: 50,
      claimedCount: 50,
    },
  ],
  coupons: [{ couponId: 1, code: "FRIEND", discount: { method: "FIXED_AMOUNT", value: 5000 }, usageLimit: 100, usedCount: 12 }],
  countedAt: "2026-03-11T22:40:00+09:00",
};
const ON_SALE: EventSales = { status: "ON_SALE", pausable: true, resumeOption: "NOT_PAUSED" };

describe("예매 현황", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(getEventWizard).mockResolvedValue(WIZARD);
    vi.mocked(getSchedule).mockResolvedValue({ dates: [] } as unknown as EventSchedule);
    vi.mocked(getBookingStatus).mockResolvedValue(STATUS);
    vi.mocked(getEventSales).mockResolvedValue(ON_SALE);
    vi.mocked(getPendingChanges).mockResolvedValue([]);
  });

  it("예매가 열리기 전에는 입장 대신 오픈 알림을 신청한 사람 수를 보인다", async () => {
    vi.mocked(getBookingStatus).mockResolvedValue({ ...STATUS, openAlertRequestCount: 184 });
    renderWithQuery(<BookingStatusTab event={EVENT} />);

    expect(await screen.findByText("184명")).toBeVisible();
    expect(screen.queryByText("입장 (지난 회차)")).toBeNull();
  });

  it("판매와 초대권을 나눠 세고 회차와 구역마다 보인다", async () => {
    renderWithQuery(<BookingStatusTab event={EVENT} />);

    expect(await screen.findByText("판매 가능 846석 중 83% · 오늘 +14석")).toBeInTheDocument();
    expect(screen.getByText("관계자석 54석 중 · 판매와 따로 셈")).toBeInTheDocument();
    expect(screen.getByText("3/10 · 티켓 87장 중 97%")).toBeInTheDocument();
    expect(screen.getByText("환불 1,240,000원 반영 · 결제 대기 제외")).toBeInTheDocument();
    const [, ended, soldOut] = within(screen.getByRole("table", { name: "회차별 판매" })).getAllByRole("row");
    expect(ended).toHaveTextContent("3/10 (화) 19:30김배우 · 박배우종료81 / 9468486%");
    expect(soldOut).toHaveTextContent("매진81 / 946–86%");

    const zones = screen.getByRole("table", { name: "구역별 판매" });
    expect(zones).toHaveTextContent("300 / 400");
    await userEvent.selectOptions(screen.getByLabelText("구역별로 볼 회차"), "30");
    expect(zones).toHaveTextContent("20 / 24");
    expect(screen.getByRole("table", { name: "조기예매 소진" })).toHaveTextContent("50 / 50장");
    expect(screen.getByRole("table", { name: "쿠폰 사용" })).toHaveTextContent("FRIEND5,000원12 / 100번");
  });

  it("예매자가 적으면 연령대 비율 대신 까닭을 적는다", async () => {
    renderWithQuery(<BookingStatusTab event={EVENT} />);

    expect(await screen.findByText("아직 예매자가 30명이 안 됩니다.")).toBeInTheDocument();
    expect(screen.queryByRole("progressbar", { name: "20대 비율" })).not.toBeInTheDocument();
  });

  it("사유를 적고 판매를 멈춘다", async () => {
    renderWithQuery(<BookingStatusTab event={EVENT} />);

    await userEvent.click(await screen.findByRole("button", { name: "중단 · 변경" }));
    await userEvent.click(screen.getByRole("button", { name: /^판매 중단/ }));
    await userEvent.type(screen.getByLabelText("사유 (선택)"), "음향 점검");
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "판매 중단" }));

    await waitFor(() => expect(pauseSales).toHaveBeenCalledWith(EVENT, "음향 점검"));
  });

  it("행사와 회차를 바꾸거나 취소하러 간다", async () => {
    renderWithQuery(<BookingStatusTab event={EVENT} />);

    await userEvent.click(await screen.findByRole("button", { name: "중단 · 변경" }));
    expect(screen.getByRole("link", { name: /^행사 취소/ })).toHaveAttribute("href", "/organizer/12/events/7/cancel");
    const [, ended] = within(screen.getByRole("table", { name: "회차별 판매" })).getAllByRole("row");
    await userEvent.click(within(ended).getByRole("button", { name: "3/10 (화) 19:30 회차 메뉴" }));
    expect(within(ended).getByRole("link", { name: "공연 지연 처리" })).toHaveAttribute("href", "/organizer/12/events/7/sessions/30/delay");
  });

  it("승인을 기다리는 연기를 보이고 거둘 수 있다", async () => {
    vi.mocked(getPendingChanges).mockResolvedValue([
      {
        requestId: 5,
        kind: "POSTPONEMENT",
        sessions: [{ sessionId: 31, before: { date: "2026-03-21", startTime: "14:00" }, after: { date: "2026-03-28", startTime: "14:00" } }],
        newFloorPlan: false,
        reason: "설비 고장",
        requestedAt: "2026-03-11T10:00:00+09:00",
      },
    ]);
    renderWithQuery(<BookingStatusTab event={EVENT} />);

    expect(await screen.findByText(/3\/21 \(토\) 14:00 → 3\/28 \(토\) 14:00\. 승인되면/)).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "신청 취소" }));
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "신청 취소" }));

    expect(withdrawChange).toHaveBeenCalledWith(EVENT, 5);
  });

  it("멈춘 판매는 까닭과 함께 다시 열 수 있다", async () => {
    vi.mocked(getEventSales).mockResolvedValue({
      status: "SALES_PAUSED",
      pausable: false,
      resumeOption: "AVAILABLE",
      pausedAt: "2026-03-12T14:20:00+09:00",
      pauseReason: "음향 점검",
    });
    renderWithQuery(<BookingStatusTab event={EVENT} />);

    expect(await screen.findByText("음향 점검 · 3월 12일 14:20부터")).toBeVisible();
    expect(screen.queryByRole("button", { name: /^판매 중단/ })).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "판매 재개" }));
    expect(resumeSales).toHaveBeenCalledWith(EVENT);
  });

  it("관리자가 멈춘 판매에는 재개 버튼을 두지 않는다", async () => {
    vi.mocked(getEventSales).mockResolvedValue({ status: "SALES_PAUSED", pausable: false, resumeOption: "HELD_BY_ADMIN" });
    renderWithQuery(<BookingStatusTab event={EVENT} />);

    expect(await screen.findByText("관리자 조치로 중단됨")).toBeVisible();
    expect(screen.queryByRole("button", { name: "판매 재개" })).not.toBeInTheDocument();
  });
});
