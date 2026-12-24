import { act, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { unlockEvent } from "./eventApi";
import { EventDetail } from "./EventDetail";
import { EventPasswordForm } from "./EventPasswordForm";
import type { PublicEvent } from "@/shared/event/loadEvent";

const refresh = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ refresh }) }));
vi.mock("./eventApi", () => ({ unlockEvent: vi.fn() }));

beforeEach(() => {
  vi.resetAllMocks();
  vi.stubGlobal("IntersectionObserver", class { observe() {} disconnect() {} });
});

type Session = PublicEvent["sessions"][number];

const session = (sessionId: number, changes: Partial<Session> = {}): Session => ({
  sessionId,
  date: `2026-03-${10 + sessionId}`,
  startTime: "19:30",
  status: "ON_SALE",
  remaining: 42,
  zones: [],
  ...changes,
});

const event = (changes: Partial<PublicEvent> = {}): PublicEvent => ({
  serverTime: "2026-02-27T07:47:15+09:00",
  preview: false,
  status: "ON_SALE",
  publicAddress: "abc",
  title: "열두 번째 달",
  type: "PERFORMANCE",
  categoryName: "연극",
  introduction: "소개",
  venueName: "새벽 소극장",
  venueAddress: "서울",
  minimumAge: 0,
  maxSeatsPerSelection: 4,
  sessionMode: "TIMED",
  sessions: [session(1)],
  zones: [{ zoneId: 1, kind: "DESIGNATED", name: "R석", color: "#8E4EC6", lowestPrice: 50000, highestPrice: 55000 }],
  bundles: [],
  cancellationFeeTiers: [{ fromDaysBefore: 0, deductionRate: 0 }],
  organizerName: "극단 새벽",
  organizerClosed: false,
  ...changes,
});

const show = (changes?: Partial<PublicEvent>) => renderWithQuery(<EventDetail event={event(changes)} />);

describe("행사 상세", () => {
  it("판매 중이면 이 행사의 예매 화면으로 간다", () => {
    show();

    expect(screen.getByRole("link", { name: "예매하기" })).toHaveAttribute("href", "/events/abc/booking");
    expect(screen.getByText("50,000원 ~ 55,000원")).toBeVisible();
    expect(screen.getByText(/비사업자 주최자입니다/)).toBeVisible();
  });

  it.each<[string, Partial<PublicEvent>]>([
    ["판매 일시 중단", { status: "SALES_PAUSED", pauseReason: "무대 점검" }],
    ["예매 종료", { status: "ENDED", endedOn: "2026-03-22" }],
    ["예매 종료", { status: "CANCELLED" }],
    ["매진", { sessions: [session(1, { badge: "SOLD_OUT", remaining: 0 }), session(2, { status: "SALES_CLOSED", remaining: null })] }],
    ["예매 오픈 전", { status: "AWAITING_OPEN", bookingOpensAt: "2026-03-01T10:00:00+09:00" }],
    ["미리보기에서는 예매할 수 없습니다", { status: "DRAFT", preview: true }],
  ])("예매할 수 없으면 버튼 자리에 '%s'라고 적는다", (label, changes) => {
    show(changes);

    expect(screen.queryByRole("link", { name: "예매하기" })).toBeNull();
    expect(screen.getByRole("button", { name: label })).toBeDisabled();
  });

  it("주최자가 닫혔으면 활동 종료 배지를 붙인다", () => {
    show({ status: "ENDED", organizerClosed: true });

    expect(screen.getByText("활동 종료")).toBeVisible();
  });

  it("회차마다 잔여와 매진, 마감, 취소를 가른다", () => {
    show({
      sessions: [
        session(1),
        session(2, { badge: "SOLD_OUT", remaining: 0 }),
        session(3, { status: "SALES_CLOSED", remaining: null }),
        session(4, { status: "CANCELLED", remaining: null }),
      ],
    });

    const rows = screen.getAllByRole("listitem").map((row) => row.textContent);
    expect(rows).toEqual(expect.arrayContaining(["3/11 (수) 19:30잔여 42석", "3/12 (목) 19:30매진", "3/13 (금) 19:30예매 마감", "3/14 (토) 19:30취소"]));
  });

  it("회차가 많으면 접어 두고, 누르면 모두 보인다", async () => {
    show({ sessions: [1, 2, 3, 4, 5, 6].map((id) => session(id)) });
    expect(screen.queryByText("3/16 (월) 19:30")).toBeNull();

    await userEvent.click(screen.getByRole("button", { name: "전체 6회차 보기" }));

    expect(screen.getByText("3/16 (월) 19:30")).toBeVisible();
  });

  it("오픈까지 남은 시간은 휴대폰 시계가 아니라 서버 시각에서 세고, 다 되면 새로 불러온다", () => {
    vi.useFakeTimers({ now: new Date("2020-01-01") });
    try {
      show({ status: "AWAITING_OPEN", bookingOpensAt: "2026-03-01T10:00:00+09:00" });
      expect(screen.getByText("3월 1일 (일) 10:00에 예매가 열립니다")).toBeVisible();
      expect(screen.getByRole("timer")).toHaveTextContent("2일 02:12:45 남았습니다");

      act(() => vi.advanceTimersByTime(45_000));
      expect(screen.getByRole("timer")).toHaveTextContent("2일 02:12:00 남았습니다");

      act(() => vi.advanceTimersByTime(3 * 24 * 3600 * 1000));
      act(() => vi.advanceTimersByTime(1000));
      expect(refresh).toHaveBeenCalled();
    } finally {
      vi.useRealTimers();
    }
  });
});

describe("암호 보호 행사", () => {
  it("틀리면 칸 아래에 서버 문구를 보이고, 맞히면 화면을 새로 불러온다", async () => {
    vi.mocked(unlockEvent).mockRejectedValueOnce(new ApiError("암호가 맞지 않습니다.", 409, "EVENT_PASSWORD_MISMATCH", {}));
    renderWithQuery(<EventPasswordForm publicAddress="abc" message="암호가 필요한 행사입니다" />);
    expect(screen.getByRole("button", { name: "확인" })).toBeDisabled();

    await userEvent.type(screen.getByLabelText("암호"), "1234");
    await userEvent.click(screen.getByRole("button", { name: "확인" }));
    expect(await screen.findByText("암호가 맞지 않습니다.")).toBeVisible();
    expect(refresh).not.toHaveBeenCalled();

    await userEvent.click(screen.getByRole("button", { name: "확인" }));
    expect(unlockEvent).toHaveBeenLastCalledWith("abc", "1234");
    expect(refresh).toHaveBeenCalled();
  });
});
