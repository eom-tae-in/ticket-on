import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { getPaymentForm, requestBooking, settlePayment, type PaymentForm, type PaymentOutcome } from "./paymentApi";
import { keepPaymentFailure } from "./paymentFailure";
import { PaymentReturned } from "./PaymentReturned";
import { PaymentScreen } from "./PaymentScreen";
import { PaymentWindowError, preparePaymentWindow } from "./paymentWindow";
import { startSeatHold } from "./seatHoldApi";
import { testEvent, testHold, testTicket } from "./testEvent";

const router = { replace: vi.fn() };
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./seatHoldApi");
vi.mock("./paymentApi");
vi.mock("./paymentWindow", async (original) => ({ ...(await original<typeof import("./paymentWindow")>()), preparePaymentWindow: vi.fn() }));

const ticket = { zoneName: "R석", place: "R석 4열 5번", regularPrice: 50000, discountKind: "NONE", price: 50000 } as const;
const form = (changes: Partial<PaymentForm> = {}): PaymentForm => ({
  holdId: 900,
  secondsLeft: 600,
  tickets: [ticket, { ...ticket, place: "R석 4열 6번" }],
  couponApplied: false,
  couponDiscount: 0,
  totalPrice: 100000,
  bookerName: "김서연",
  bookerPhoneNumber: "010-****-5678",
  consents: [
    { item: "CANCELLATION_POLICY", text: "취소·환불 규정을 확인했습니다" },
    { item: "AGE_RESTRICTION", text: "본인은 만 15세 이상입니다" },
  ],
  ...changes,
});
const outcome = (changes: Partial<PaymentOutcome>): PaymentOutcome => ({
  bookingId: 31,
  holdId: 900,
  publicAddress: "abc",
  status: "PAID",
  refundedForError: false,
  seatsHeld: true,
    change: false,
  secondsLeft: 300,
  ...changes,
});

const openWindow = vi.fn();
const target = { publicAddress: "abc", sessionIds: [1] };
const show = () => renderWithQuery(<PaymentScreen event={testEvent()} target={target} toss={{ clientKey: "test" }} />);
const payButton = () => screen.findByRole("button", { name: /결제하기/ });
async function agreeAll() {
  for (const box of await screen.findAllByRole("checkbox")) {
    await userEvent.click(box);
  }
}

beforeEach(() => {
  vi.resetAllMocks();
  sessionStorage.clear();
  vi.mocked(startSeatHold).mockResolvedValue(testHold([testTicket(), testTicket()]));
  vi.mocked(getPaymentForm).mockResolvedValue(form());
  vi.mocked(requestBooking).mockResolvedValue({ bookingNumber: "0091", amount: 100000, orderName: "열두 번째 달", secondsLeft: 420 });
  vi.mocked(preparePaymentWindow).mockResolvedValue(openWindow);
});

describe("결제", () => {
  it("동의를 모두 해야 결제창을 열고, 서버가 준 금액으로 연다", async () => {
    show();
    expect(await payButton()).toBeDisabled();

    await agreeAll();
    await userEvent.click(await payButton());

    expect(requestBooking).toHaveBeenCalledWith(900, ["CANCELLATION_POLICY", "AGE_RESTRICTION"], undefined);
    expect(openWindow).toHaveBeenCalledWith(expect.objectContaining({ bookingNumber: "0091", amount: 100000 }), expect.stringContaining("payment?sessions=1"));
  });

  it("쿠폰을 넣으면 할인한 금액이 되고, 못 쓰는 쿠폰이면 칸 아래에 까닭을 보인다", async () => {
    show();
    const field = await screen.findByRole("textbox", { name: "쿠폰 코드" });
    vi.mocked(getPaymentForm).mockRejectedValueOnce(new ApiError("선착순 수량이 모두 소진된 코드입니다", 409, "COUPON_USES_EXHAUSTED", {}));
    await userEvent.type(field, "FRIEND10{Enter}");
    expect(await screen.findByText("선착순 수량이 모두 소진된 코드입니다")).toBeVisible();
    expect(requestBooking).not.toHaveBeenCalled();

    vi.mocked(getPaymentForm).mockResolvedValue(form({ couponApplied: true, couponDiscount: 20000, totalPrice: 80000 }));
    await userEvent.click(screen.getByRole("button", { name: "적용" }));

    expect(await screen.findByRole("button", { name: "80,000원 결제하기" })).toBeVisible();
    expect(screen.getByText("−20,000원")).toBeVisible();
  });

  it("결제창을 닫으면 그대로 다시 결제할 수 있고, 카드가 거절되면 까닭을 보인다", async () => {
    show();
    await agreeAll();
    openWindow.mockRejectedValue(new PaymentWindowError("USER_CANCEL", "취소되었습니다."));
    vi.mocked(settlePayment).mockResolvedValue(outcome({ status: "AWAITING_PAYMENT" }));
    await userEvent.click(await payButton());
    expect(screen.queryByText("결제가 되지 않았습니다")).toBeNull();

    vi.mocked(settlePayment).mockResolvedValue(outcome({ status: "FAILED", failureMessage: "카드 한도를 넘었습니다." }));
    await userEvent.click(await payButton());
    expect(await screen.findByText(/카드 한도를 넘었습니다\. 좌석은 그대로/)).toBeVisible();
  });

  it("고른 자리가 없으면 자리 고르기로 보낸다", async () => {
    vi.mocked(startSeatHold).mockResolvedValue(testHold());
    show();

    await waitFor(() => expect(router.replace).toHaveBeenCalledWith("/events/abc/booking/seats?sessions=1"));
  });

  it("실패하고 돌아온 까닭은 한 번만 보인다", async () => {
    keepPaymentFailure("카드 한도를 넘었습니다.");
    show();

    expect(await screen.findByText("결제가 되지 않았습니다")).toBeVisible();
    expect(sessionStorage).toHaveLength(0);
  });
});

describe("결제창에서 돌아온 뒤", () => {
  const returned = { result: "success", bookingNumber: "0091", paymentKey: "key", amount: 100000 } as const;
  const comeBack = (result: Partial<PaymentOutcome>) => {
    vi.mocked(settlePayment).mockResolvedValue(outcome(result));
    renderWithQuery(<PaymentReturned reselectHref="/events/abc/booking" returned={returned} paymentHref="/pay" />);
  };

  it("승인되면 완료 화면으로 간다", async () => {
    comeBack({ status: "PAID" });
    await waitFor(() => expect(router.replace).toHaveBeenCalledWith("/bookings/31/complete"));
  });

  it("실패했는데 자리가 남아 있으면 결제 화면으로, 자리도 끝났으면 다시 고르게 한다", async () => {
    comeBack({ status: "FAILED", failureMessage: "카드 한도를 넘었습니다." });
    await waitFor(() => expect(router.replace).toHaveBeenCalledWith("/pay"));
    router.replace.mockClear();

    comeBack({ status: "FAILED", failureMessage: "카드 한도를 넘었습니다.", seatsHeld: false });
    expect(await screen.findByRole("link", { name: "좌석 다시 고르기" })).toHaveAttribute("href", "/events/abc/booking");
    expect(router.replace).not.toHaveBeenCalled();
  });

  it("결과를 모르면 다시 결제하지 말라고 알린다", async () => {
    comeBack({ status: "NEEDS_CONFIRMATION" });
    expect(await screen.findByText("결제를 확인하고 있습니다")).toBeVisible();
    expect(screen.getByText(/다시 결제하지 마세요/)).toBeVisible();
  });
});
