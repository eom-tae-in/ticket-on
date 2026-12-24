import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { bookingStepHref, bookingTargetOf } from "./bookingTarget";
import { ChangeConfirmScreen } from "./ChangeConfirmScreen";
import { ChangeStartScreen } from "./ChangeStartScreen";
import type { BookingChangeForm } from "./loadBooking";
import { getBookingChange, requestBookingChange, settlePayment, type BookingChange, type PaymentOutcome } from "./paymentApi";
import { PaymentReturned } from "./PaymentReturned";
import { preparePaymentWindow } from "./paymentWindow";
import { startSeatHold } from "./seatHoldApi";
import { testEvent, testHold, testSession, testTicket } from "./testEvent";

const router = { replace: vi.fn(), push: vi.fn() };
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./seatHoldApi");
vi.mock("./paymentApi");
vi.mock("./paymentWindow", async (original) => ({ ...(await original<typeof import("./paymentWindow")>()), preparePaymentWindow: vi.fn() }));
// 서버에서만 도는 파일이라 화면 테스트에서는 부르지 않는다
vi.mock("./loadBooking", () => ({}));

const session = { date: "2026-03-14", startTime: "19:30", forfeited: false, cancelled: false, entered: false };
/** 이틀 전, 공제 30% */
const refund = {
  paidAmount: 50000,
  alreadyRefundedAmount: 0,
  discountKind: "NONE",
  viewingDate: "2026-03-14",
  daysBefore: 2,
  deductionRate: 30,
  deduction: 15000,
  deductionExempt: false,
  refundAmount: 35000,
  compensation: 0,
} as const;
const change: BookingChange = {
  holdId: 900,
  bookingId: 31,
  eventTitle: "열두 번째 달",
  secondsLeft: 500,
  tickets: [
    {
      currentLabel: "S석 12열 7번",
      currentSessions: [session],
      refund,
      newLabel: "A석 5열 3번",
      newSessions: [session],
      regularPrice: 30000,
      discountKind: "NONE",
      price: 30000,
    },
  ],
  refundAmount: 35000,
  paymentAmount: 30000,
  returnedToAudience: 5000,
  additionalPayment: 0,
  consents: [{ item: "CANCELLATION_POLICY", text: "취소·환불 규정을 확인했습니다" }],
};
const target = { publicAddress: "abc", sessionIds: [1], change: { bookingId: 31, ticketIds: [77] } };

beforeEach(() => {
  vi.resetAllMocks();
  sessionStorage.clear();
});

describe("좌석 · 회차 변경", () => {
  it("바꿀 티켓과 회차가 주소에 남아 새로 고쳐도 이어진다", () => {
    const change = { bookingId: 31, ticketIds: [77, 78] };
    const href = bookingStepHref("seats", { ...target, change });
    expect(href).toBe("/events/abc/booking/seats?sessions=1&tickets=77-78&change=31");
    expect(bookingTargetOf(testEvent(), Object.fromEntries(new URL(href, "http://localhost").searchParams))).toEqual({ ...target, change });
    expect(bookingStepHref("payment", target)).toBe("/bookings/31/change?sessions=1&tickets=77");
  });

  it("바꿀 티켓과 회차를 고르면 기존 자리를 둔 채 새 자리를 고르러 간다", async () => {
    vi.mocked(startSeatHold).mockResolvedValue(testHold());
    const form: BookingChangeForm = {
      bookingId: 31,
      bookingNumber: "...0091",
      eventTitle: "열두 번째 달",
      publicAddress: "abc",
      tickets: [
        { ticketId: 77, label: "S석 12열 7번", sessions: [session], refund },
        { ticketId: 78, label: "S석 12열 8번", sessions: [session], refund },
        { ticketId: 79, label: "S석 12열 9번", sessions: [session], refusalMessage: "변경할 수 있는 기한이 지났습니다." },
      ],
      sessions: [testSession(1), testSession(2, { startTime: "15:00" })],
    };
    renderWithQuery(<ChangeStartScreen form={form} event={testEvent()} />);

    expect(screen.getByRole("checkbox", { name: /^S석 12열 9번/ })).toBeDisabled();
    await userEvent.click(screen.getByRole("checkbox", { name: /^S석 12열 7번 · 50,000원/ }));
    expect(screen.getByRole("button", { name: "새 좌석 1석 고르기" })).toBeDisabled();
    await userEvent.click(screen.getByRole("radio", { name: /15:00/ }));
    await userEvent.click(screen.getByRole("button", { name: "새 좌석 1석 고르기" }));

    expect(startSeatHold).toHaveBeenCalledWith({ ...target, sessionIds: [2] });
    expect(router.push).toHaveBeenCalledWith("/events/abc/booking/seats?sessions=2&tickets=77&change=31");
  });

  describe("계산 확인", () => {
    const openWindow = vi.fn();
    const show = () => renderWithQuery(<ChangeConfirmScreen event={testEvent()} target={target} toss={{ clientKey: "test" }} />);
    beforeEach(() => {
      vi.mocked(startSeatHold).mockResolvedValue(testHold([testTicket()], { changedBookingId: 31 }));
      vi.mocked(getBookingChange).mockResolvedValue(change);
      vi.mocked(preparePaymentWindow).mockResolvedValue(openWindow);
      vi.mocked(requestBookingChange).mockResolvedValue({ bookingNumber: "0091", amount: 30000, orderName: "1매 변경", secondsLeft: 420 });
    });

    it("환불과 결제를 나눠 보이고, 동의하면 새 티켓 가격으로 결제창을 연다", async () => {
      show();
      expect(await screen.findByText("돌려받는 돈")).toBeVisible();
      expect(screen.getByText("공제 3/14 기준 2일 전 · 30%")).toBeVisible();
      expect(screen.getByText("취소 후 다시 예매하는 것과 동일한 금액입니다.")).toBeVisible();
      expect(screen.getByText(/카드 내역에 환불과 결제가 각각 표시됩니다/)).toBeVisible();

      await userEvent.click(screen.getByRole("checkbox"));
      await userEvent.click(screen.getByRole("button", { name: "변경 확정" }));

      expect(requestBookingChange).toHaveBeenCalledWith(change, ["CANCELLATION_POLICY"]);
      expect(openWindow).toHaveBeenCalledWith(expect.objectContaining({ amount: 30000 }), expect.stringContaining("/bookings/31/change?sessions=1&tickets=77"));
    });

    it("그사이 공제가 달라졌으면 바뀐 금액을 다시 보인다", async () => {
      show();
      await userEvent.click(await screen.findByRole("checkbox"));
      vi.mocked(requestBookingChange).mockRejectedValue(new ApiError("환불 또는 결제 금액이 바뀌었습니다. 금액을 다시 확인해 주세요.", 409, "CHANGE_AMOUNT_CHANGED", {}));
      vi.mocked(getBookingChange).mockResolvedValue({ ...change, refundAmount: 5000, returnedToAudience: 0, additionalPayment: 25000 });
      await userEvent.click(screen.getByRole("button", { name: "변경 확정" }));

      expect(await screen.findByText("더 내는 돈")).toBeVisible();
      expect(screen.getByText(/금액이 바뀌었습니다/)).toBeVisible();
      expect(openWindow).not.toHaveBeenCalled();
    });

    it("새 자리를 다 고르지 않았으면 좌석 선택으로 돌려보낸다", async () => {
      vi.mocked(startSeatHold).mockResolvedValue(testHold([]));
      show();

      await waitFor(() => expect(router.replace).toHaveBeenCalledWith("/events/abc/booking/seats?sessions=1&tickets=77&change=31"));
    });
  });

  describe("결제한 뒤", () => {
    const returned = { result: "success", bookingNumber: "0091", paymentKey: "key", amount: 30000 } as const;
    const outcome: PaymentOutcome = { bookingId: 31, holdId: 900, publicAddress: "abc", status: "PAID", refundedForError: false, seatsHeld: false, change: true, secondsLeft: 0 };
    const show = () => renderWithQuery(<PaymentReturned reselectHref="/bookings/31/change" returned={returned} paymentHref="/bookings/31/change?sessions=1" />);

    it("바뀐 티켓이 보이게 내 티켓으로 간다", async () => {
      vi.mocked(settlePayment).mockResolvedValue(outcome);
      show();
      await waitFor(() => expect(router.replace).toHaveBeenCalledWith("/tickets"));
    });

    it("새 자리를 확정하지 못했으면 기존 티켓이 그대로라고 알린다", async () => {
      vi.mocked(settlePayment).mockResolvedValue({ ...outcome, refundedForError: true });
      show();
      expect(await screen.findByText("변경되지 않았습니다")).toBeVisible();
      expect(screen.getByText(/기존 티켓은 그대로 쓸 수 있습니다/)).toBeVisible();
      expect(router.replace).not.toHaveBeenCalled();
    });
  });
});
