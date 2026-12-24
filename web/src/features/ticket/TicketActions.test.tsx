import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import type { TicketRefund } from "@/shared/ticket/refundBasis";
import type { CancellationChoice } from "@/shared/ticket/useCancellationChoices";
import { CancellationScreen } from "./CancellationScreen";
import { DayForfeitScreen } from "./DayForfeitScreen";
import { QrReissueScreen } from "./QrReissueScreen";
import { cancelTickets, forfeitDay, getCancellationForm, getDayForfeitForm, getQrReissueForm, requestQrReissue } from "./ticketApi";

const router = { replace: vi.fn() };
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./ticketApi");

const session = { date: "2026-03-15", startTime: "19:30", forfeited: false, cancelled: false, entered: false };
/** 6일 전, 공제 20% */
const refund = (paidAmount: number, changes: Partial<TicketRefund> = {}): TicketRefund => ({
  paidAmount,
  alreadyRefundedAmount: 0,
  discountKind: "NONE",
  viewingDate: "2026-03-15",
  daysBefore: 6,
  deductionRate: 20,
  deduction: paidAmount * 0.2,
  deductionExempt: false,
  refundAmount: paidAmount * 0.8,
  compensation: 0,
  ...changes,
});
const choice = (
  ticketId: number,
  label: string,
  tickets: TicketRefund[],
  changes: Partial<CancellationChoice> = {},
): CancellationChoice => ({ ticketId, label, byQuantity: false, sessions: [session], tickets, performerChanges: [], ...changes });
const booking = (bookingId: number, choices: CancellationChoice[]) => ({
  bookingId,
  bookingNumber: `...00${bookingId}`,
  bookedAt: "2026-03-01T10:00:00+09:00",
  choices,
});

beforeEach(() => vi.resetAllMocks());

describe("예매 취소", () => {
  const show = () => renderWithQuery(<CancellationScreen publicAddress="abc" />);
  const confirm = async () => userEvent.click(await screen.findByRole("button", { name: "환불받기" }));
  beforeEach(() => {
    // jsdom에는 창을 여는 기능이 없다
    HTMLDialogElement.prototype.showModal = function () {
      this.open = true;
    };
    HTMLDialogElement.prototype.close = function () {
      this.open = false;
    };
  });

  it("고른 좌석의 계산을 보이고, 확인받은 뒤 그 금액으로 취소한다", async () => {
    vi.mocked(getCancellationForm).mockResolvedValue({
      eventTitle: "열두 번째 달",
      bookings: [
        booking(91, [choice(1, "R석 4열 5번", [refund(40000)]), choice(2, "R석 4열 6번", [refund(50000)])]),
        booking(34, [choice(3, "R석 7열 1번", [refund(50000)])]),
      ],
    });
    show();
    expect(await screen.findByRole("button", { name: "취소할 티켓을 골라 주세요" })).toBeDisabled();

    await userEvent.click(screen.getByRole("checkbox", { name: /^R석 4열 6번 · 50,000원/ }));
    await userEvent.click(screen.getByRole("checkbox", { name: /^R석 7열 1번 · 50,000원/ }));
    expect(screen.getByText("취소 공제 (3/15 기준 6일 전 · 20%)").nextElementSibling).toHaveTextContent("−20,000원");
    expect(screen.getByText("2건으로 나누어 처리")).toBeVisible();

    await userEvent.click(screen.getByRole("button", { name: "2장 취소 · 80,000원 환불" }));
    expect(cancelTickets).not.toHaveBeenCalled();
    await confirm();

    expect(cancelTickets).toHaveBeenCalledWith(
      "abc",
      [
        { ticketId: 2, count: 1 },
        { ticketId: 3, count: 1 },
      ],
      80000,
    );
    await waitFor(() => expect(router.replace).toHaveBeenCalledWith("/tickets"));
  });

  it("매수로 고르면 비싼 것부터 세고, 면제된 티켓은 배상까지 더한다", async () => {
    const exempt = { deduction: 0, deductionExempt: true };
    vi.mocked(getCancellationForm).mockResolvedValue({
      eventTitle: "페스티벌",
      bookings: [
        booking(91, [
          choice(
            1,
            "스탠딩",
            [
              refund(50000, { ...exempt, refundAmount: 50000, compensation: 5000 }),
              refund(35000, { ...exempt, refundAmount: 35000, compensation: 3500 }),
            ],
            { byQuantity: true, performerChanges: ["주연 김배우 → 이배우"] },
          ),
        ]),
      ],
    });
    show();
    expect(await screen.findByText("출연자가 바뀌었습니다: 주연 김배우 → 이배우")).toBeVisible();

    await userEvent.click(
      within(await screen.findByRole("group", { name: "스탠딩 취소할 매수" })).getByRole("button", { name: "한 장 더하기" }),
    );

    expect(screen.getByText("금액이 높은 티켓부터 취소됩니다.")).toBeVisible();
    expect(screen.getByText("취소 공제 (면제)")).toBeVisible();
    expect(screen.getByText("배상 (10%)").nextElementSibling).toHaveTextContent("+5,000원");
    expect(screen.getByRole("button", { name: "1장 취소 · 55,000원 환불" })).toBeEnabled();
  });

  it("그사이 금액이 바뀌었으면 취소하지 않고 바뀐 금액을 다시 보인다", async () => {
    vi.mocked(getCancellationForm).mockResolvedValueOnce({
      eventTitle: "공연",
      bookings: [booking(91, [choice(1, "R석 4열 5번", [refund(50000)])])],
    });
    vi.mocked(cancelTickets).mockRejectedValue(
      new ApiError("환불 금액이 바뀌었습니다. 금액을 다시 확인해 주세요.", 409, "CANCELLATION_REFUND_CHANGED", {}),
    );
    show();
    await userEvent.click(await screen.findByRole("checkbox"));
    vi.mocked(getCancellationForm).mockResolvedValue({
      eventTitle: "공연",
      bookings: [
        booking(91, [
          choice(1, "R석 4열 5번", [refund(50000, { daysBefore: 2, deductionRate: 30, deduction: 15000, refundAmount: 35000 })]),
        ]),
      ],
    });
    await userEvent.click(screen.getByRole("button", { name: "1장 취소 · 40,000원 환불" }));
    await confirm();

    expect(await screen.findByRole("button", { name: "1장 취소 · 35,000원 환불" })).toBeEnabled();
    expect(screen.getByText("환불 금액이 바뀌었습니다. 금액을 다시 확인해 주세요.")).toBeVisible();
    expect(router.replace).not.toHaveBeenCalled();
  });

  it("취소할 수 없는 티켓은 고를 수 없고 까닭을 보인다", async () => {
    vi.mocked(getCancellationForm).mockResolvedValue({
      eventTitle: "공연",
      bookings: [booking(91, [choice(1, "R석 4열 5번", [], { refusalMessage: "취소할 수 있는 기한이 지났습니다." })])],
    });
    show();

    expect(await screen.findByRole("checkbox")).toBeDisabled();
    expect(screen.getByText(/취소할 수 있는 기한이 지났습니다/)).toBeVisible();
  });

  it("묶음권의 바뀐 날을 포기하면 그날 몫의 계산을 보이고 돌려준다", async () => {
    const day = (date: string) => ({ date, forfeited: false, cancelled: false, entered: false });
    vi.mocked(getDayForfeitForm).mockResolvedValue({
      ticketId: 77,
      eventTitle: "늦여름 페스티벌",
      bundleName: "3일권",
      label: "스탠딩 · 2207-1",
      sessions: [day("2026-08-28"), day("2026-08-29"), day("2026-08-30")],
      paidAmount: 89500,
      discountKind: "COUPON",
      discountAmount: 5000,
      days: [
        {
          sessionId: 12,
          session: day("2026-08-29"),
          changes: ["밴드 파도 → 밴드 물결"],
          dayPrice: 35000,
          dayPriceTotal: 105000,
          refundAmount: 29833,
          compensation: 2983,
        },
      ],
    });
    renderWithQuery(<DayForfeitScreen ticketId={77} />);

    expect(await screen.findByRole("heading", { name: "8/29 포기" })).toBeVisible();
    expect(screen.getByText("결제 금액 (쿠폰 5,000원 적용)")).toBeVisible();
    expect(screen.getByText("8/29 몫 (89,500 × 35,000 ÷ 105,000)").nextElementSibling).toHaveTextContent("29,833원");
    expect(screen.getByText(/8\/28·8\/30은 그대로 들어갈 수 있습니다/)).toBeVisible();
    await userEvent.click(screen.getByRole("button", { name: "8/29 포기 · 32,816원 환불" }));
    await userEvent.click(screen.getByRole("button", { name: "환불받기" }));

    expect(forfeitDay).toHaveBeenCalledWith(77, 12);
    await waitFor(() => expect(router.replace).toHaveBeenCalledWith("/tickets"));
  });
});

describe("QR 재발행 신청", () => {
  it("티켓과 사유를 골라야 신청할 수 있고, 기타면 글을 적어야 한다", async () => {
    const ticket = { sessions: [session], requested: false };
    vi.mocked(getQrReissueForm).mockResolvedValue({
      bookingId: 31,
      bookingNumber: "...0091",
      eventTitle: "공연",
      tickets: [
        { ...ticket, ticketId: 1, label: "R석 4열 5번" },
        { ...ticket, ticketId: 2, label: "R석 4열 6번", requested: true },
      ],
    });
    renderWithQuery(<QrReissueScreen bookingId={31} />);

    const button = await screen.findByRole("button", { name: "재발행 신청" });
    expect(screen.getByRole("checkbox", { name: /^R석 4열 6번/ })).toBeDisabled();
    await userEvent.click(screen.getByRole("checkbox", { name: /^R석 4열 5번/ }));
    await userEvent.click(screen.getByRole("radio", { name: "기타 (직접 입력)" }));
    expect(button).toBeDisabled();
    await userEvent.type(screen.getByRole("textbox"), "휴대폰을 잃어버림");
    await userEvent.click(button);

    expect(requestQrReissue).toHaveBeenCalledWith(31, { ticketIds: [1], reason: "OTHER", reasonText: "휴대폰을 잃어버림" });
  });
});
