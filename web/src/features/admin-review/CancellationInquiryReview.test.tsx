import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { cancelOnBehalf, getCancellationInquiry, type CancellationInquiry } from "./adminReviewApi";
import { CancellationInquiryReview } from "./CancellationInquiryReview";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./adminReviewApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./adminReviewApi")>()),
  getCancellationInquiry: vi.fn(),
  cancelOnBehalf: vi.fn(),
}));

const sessions = [{ date: "2026-03-15", startTime: "19:30", forfeited: false, cancelled: false, entered: false }];
const refund = {
  paidAmount: 40000,
  alreadyRefundedAmount: 0,
  discountKind: "NONE" as const,
  viewingDate: "2026-03-15",
  daysBefore: 5,
  deductionRate: 10,
  deduction: 4000,
  deductionExempt: false,
  refundAmount: 36000,
  compensation: 0,
};
const INQUIRY: CancellationInquiry = {
  inquiryId: 9,
  status: "WAITING",
  inquiredAt: "2026-03-10T23:50:00+09:00",
  errorDescription: "취소를 눌렀는데 오류가 남",
  booking: {
    bookingId: 5,
    bookingNumber: "...0134",
    eventTitle: "여름의 끝",
    audienceEmail: "seoyun@example.com",
    bookedAt: "2026-03-01T10:00:00+09:00",
    paidAmount: 40000,
    tickets: [{ ticketId: 1, label: "R석 4열 5번", sessions, paidAmount: 40000 }],
  },
  choices: [{ ticketId: 1, label: "R석 4열 5번", byQuantity: false, sessions, tickets: [refund], performerChanges: [] }],
};

function show(changes: Partial<CancellationInquiry> = {}) {
  vi.mocked(getCancellationInquiry).mockResolvedValue({ ...INQUIRY, ...changes });
  renderWithQuery(<CancellationInquiryReview inquiryId={9} />);
}

async function cancelTicket() {
  await userEvent.click(await screen.findByRole("checkbox", { name: /^R석 4열 5번/ }));
  await userEvent.click(screen.getByRole("checkbox", { name: /오류 기록을 확인했습니다/ }));
  await userEvent.click(screen.getByRole("button", { name: "대신 취소 · 36,000원 환불" }));
  const buttons = screen.getAllByRole("button", { name: "대신 취소 · 36,000원 환불" });
  await userEvent.click(buttons[buttons.length - 1]);
}

beforeEach(() => vi.resetAllMocks());

describe("취소 문의 처리", () => {
  it("오류 기록을 확인해야 취소할 수 있다", async () => {
    show();
    await userEvent.click(await screen.findByRole("checkbox", { name: /^R석 4열 5번/ }));
    expect(screen.getByRole("button", { name: "대신 취소 · 36,000원 환불" })).toBeDisabled();
  });

  it("화면에 보인 환불 금액을 함께 보낸다", async () => {
    show();
    await cancelTicket();
    expect(cancelOnBehalf).toHaveBeenCalledWith(9, { choices: [{ ticketId: 1, count: 1 }], expectedReturnAmount: 36000 });
    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/admin"));
  });

  it("그사이 금액이 바뀌었으면 다시 불러오고 화면에 남는다", async () => {
    vi.mocked(cancelOnBehalf).mockRejectedValue(new ApiError("환불 금액이 바뀌었습니다.", 409, "REFUND_CHANGED", {}));
    show();
    await cancelTicket();
    expect(await screen.findByText("환불 금액이 바뀌었습니다.")).toBeVisible();
    expect(getCancellationInquiry).toHaveBeenCalledTimes(2);
    expect(router.push).not.toHaveBeenCalled();
  });
});
