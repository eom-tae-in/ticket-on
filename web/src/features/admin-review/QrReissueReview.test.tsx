import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { getQrReissueReview, rejectQrReissue, reissueQr, type QrReissueReview as Review } from "./adminReviewApi";
import { QrReissueReview } from "./QrReissueReview";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./adminReviewApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./adminReviewApi")>()),
  getQrReissueReview: vi.fn(),
  reissueQr: vi.fn(),
  rejectQrReissue: vi.fn(),
}));

const ticket = { sessions: [{ date: "2026-03-15", startTime: "19:30" }], cancelled: false, reissued: false };
const REVIEW: Review = {
  requestId: 12,
  status: "REQUESTED",
  bookingNumber: "...0091",
  eventTitle: "여름의 끝",
  reason: "티켓이 외부에 유출됨",
  requestedAt: "2026-03-12T21:10:00+09:00",
  tickets: [
    { ...ticket, ticketId: 1, label: "R석 4열 5번" },
    { ...ticket, ticketId: 2, label: "R석 4열 6번" },
    { ...ticket, ticketId: 3, label: "R석 4열 7번", cancelled: true },
  ],
};

function show(changes: Partial<Review> = {}) {
  vi.mocked(getQrReissueReview).mockResolvedValue({ ...REVIEW, ...changes });
  renderWithQuery(<QrReissueReview requestId={12} />);
}

beforeEach(() => vi.resetAllMocks());

describe("QR 재발행 처리", () => {
  it("신청한 티켓이 모두 골라져 있고, 고른 것만 재발행한다", async () => {
    show();
    expect(await screen.findByRole("button", { name: "2장 재발행" })).toBeEnabled();
    expect(screen.getByRole("checkbox", { name: /^R석 4열 7번/ })).toBeDisabled();

    await userEvent.click(screen.getByRole("checkbox", { name: /^R석 4열 6번/ }));
    await userEvent.click(screen.getByRole("button", { name: "1장 재발행" }));

    expect(reissueQr).toHaveBeenCalledWith(12, [1]);
    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/admin"));
  });

  it("반려하려면 사유를 적어야 한다", async () => {
    show();
    await userEvent.click(await screen.findByRole("button", { name: "반려" }));
    expect(screen.getByRole("button", { name: "반려하기" })).toBeDisabled();
    await userEvent.type(screen.getByRole("textbox", { name: "반려 사유" }), "본인 확인이 되지 않음");
    await userEvent.click(screen.getByRole("button", { name: "반려하기" }));

    expect(rejectQrReissue).toHaveBeenCalledWith(12, "본인 확인이 되지 않음");
  });

  it("이미 처리한 신청은 결과만 보인다", async () => {
    show({ status: "REJECTED", reviewedAt: "2026-03-13T10:00:00+09:00", rejectionReason: "본인 확인이 되지 않음" });
    expect(await screen.findByText("반려한 신청입니다")).toBeVisible();
    expect(screen.queryByRole("button")).toBeNull();
  });
});
