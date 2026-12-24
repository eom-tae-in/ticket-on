import { screen, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { getEventWizard, getSchedule, type EventSchedule, type EventWizard } from "@/shared/event/organizerEventApi";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { getEventSettlement, type EventSettlement } from "./settlementApi";
import { SettlementTab } from "./SettlementTab";

vi.mock("./settlementApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./settlementApi")>()),
  getEventSettlement: vi.fn(),
}));

vi.mock("@/shared/event/organizerEventApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/event/organizerEventApi")>()),
  getEventWizard: vi.fn(),
  getSchedule: vi.fn(),
}));

const EVENT = { organizerId: 12, eventId: 7 };
const SETTLEMENT: EventSettlement = {
  state: "PENDING",
  dueDate: "2025-12-23",
  cancelled: false,
  firstDate: "2025-12-05",
  lastDate: "2025-12-14",
  soldTickets: 688,
  invitedTickets: 31,
  amounts: {
    sales: 26_880_000,
    refunds: 1_120_000,
    netSales: 25_760_000,
    compensation: 36_000,
    delayRefund: 0,
    fee: 0,
    previousReceivable: 0,
    balance: 25_724_000,
  },
  deductions: [{ cause: "PERFORMER_CHANGE", dates: ["2025-12-11"], ticketCount: 9, amount: 36_000 }],
  sessions: [
    {
      sessionId: 31,
      date: "2025-12-11",
      startTime: "19:30",
      cancelled: false,
      amount: 3_600_000,
      zones: [{ zoneId: 1, name: "R석", ticketCount: 90, amount: 3_600_000 }],
    },
  ],
  compensationUndecided: false,
  openReceivable: 0,
};

/** 이름이 같은 줄의 값 */
function valueOf(label: string) {
  return screen.getByText(label).nextElementSibling;
}

describe("정산", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(getEventWizard).mockResolvedValue({
      eventId: 7,
      status: "ENDED",
      basicInformation: { title: "겨울 손님", venueName: "대학로 소극장 늘봄" },
      bookingSettings: {},
    } as EventWizard);
    vi.mocked(getSchedule).mockResolvedValue({ dates: [] } as unknown as EventSchedule);
    vi.mocked(getEventSettlement).mockResolvedValue(SETTLEMENT);
  });

  it("예정일과 배상 줄을 보이고, 판매액을 회차와 구역으로 나눈다", async () => {
    renderWithQuery(<SettlementTab event={EVENT} />);

    expect(await screen.findByText("정산 예정일: 12월 23일 (화) · 행사 종료 후 영업일 7일 이내")).toBeVisible();
    expect(valueOf("총 판매액 (688장)")).toHaveTextContent("26,880,000원");
    expect(valueOf("배상 (12/11 출연자 변경 · 취소 9장)")).toHaveTextContent("−36,000원");
    expect(valueOf("지연 환급")).toHaveTextContent(/^0원$/);
    expect(valueOf("정산 예정액")).toHaveTextContent("25,724,000원");
    expect(screen.getByText("정산 대기")).toBeVisible();
    expect(screen.queryByText(/^미수금/)).not.toBeInTheDocument();
    const [, session, zone] = within(screen.getByRole("table")).getAllByRole("row");
    expect(session).toHaveTextContent("12/11 (목) 19:3090장3,600,000원");
    expect(zone).toHaveTextContent("R석90장3,600,000원");
  });

  it("취소된 행사가 마이너스로 정산되면 미수금이 맨 위에 보인다", async () => {
    vi.mocked(getEventSettlement).mockResolvedValue({
      ...SETTLEMENT,
      state: "COMPLETED",
      completedAt: "2025-12-24T10:00:00+09:00",
      cancelled: true,
      amounts: { ...SETTLEMENT.amounts, refunds: 26_880_000, netSales: 0, compensation: 480_000, balance: -480_000 },
      deductions: [{ cause: "EVENT_CANCELLED", dates: ["2025-12-05", "2025-12-06"], ticketCount: 120, amount: 480_000 }],
      openReceivable: 480_000,
    });
    renderWithQuery(<SettlementTab event={EVENT} />);

    expect(await screen.findByText("미수금 480,000원")).toBeVisible();
    expect(screen.getByText("12월 24일 (수)에 정산했습니다")).toBeVisible();
    expect(valueOf("배상 (12/5 외 1일 행사 취소 120장)")).toHaveTextContent("−480,000원");
    expect(valueOf("정산액")).toHaveTextContent("−480,000원");
  });

  it("불가항력 확인을 기다리면 정산액이 바뀔 수 있다고 알린다", async () => {
    vi.mocked(getEventSettlement).mockResolvedValue({ ...SETTLEMENT, cancelled: true, compensationUndecided: true });
    renderWithQuery(<SettlementTab event={EVENT} />);

    expect(await screen.findByText("불가항력 확인을 기다리는 취소가 있습니다")).toBeVisible();
    expect(screen.getByText("정산 예정일: 12월 23일 (화) · 행사 취소 후 영업일 7일 이내")).toBeVisible();
  });
});
