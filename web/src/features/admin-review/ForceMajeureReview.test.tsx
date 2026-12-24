import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { exemptCompensation, getForceMajeureReview, payCompensation, type ForceMajeureReview as Review } from "./adminReviewApi";
import { ForceMajeureReview } from "./ForceMajeureReview";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./adminReviewApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./adminReviewApi")>()),
  getForceMajeureReview: vi.fn(),
  exemptCompensation: vi.fn(),
  payCompensation: vi.fn(),
}));

const REVIEW: Review = {
  cancellationId: 31,
  organizerName: "한강 페스티벌",
  eventTitle: "여름밤 페스티벌",
  reason: "회차 취소",
  sessions: [{ date: "2026-08-29" }],
  explanation: "태풍 경보로 서울시가 야외 행사 중지를 요청했습니다.",
  occurredAt: "2026-08-28T18:00:00+09:00",
  bookers: 800,
  refundAmount: 28_000_000,
  refundsOpen: false,
  heldAmount: 2_800_000,
  decision: "AWAITING",
};

function show(changes: Partial<Review> = {}) {
  vi.mocked(getForceMajeureReview).mockResolvedValue({ ...REVIEW, ...changes });
  renderWithQuery(<ForceMajeureReview cancellationId={31} />);
}

beforeEach(() => vi.resetAllMocks());

describe("불가항력 확인", () => {
  it("한 번 더 확인받고 배상을 면제한다", async () => {
    show();
    expect(await screen.findByText("한강 페스티벌 · 여름밤 페스티벌 · 8/29 (토) 회차 취소")).toBeVisible();
    await userEvent.click(screen.getByRole("button", { name: "배상 면제" }));
    expect(exemptCompensation).not.toHaveBeenCalled();
    await userEvent.click(screen.getByRole("button", { name: "면제하기" }));

    expect(exemptCompensation).toHaveBeenCalledWith(31);
    expect(payCompensation).not.toHaveBeenCalled();
    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/admin"));
  });

  it("이미 정한 건은 결과만 보인다", async () => {
    show({ decision: "PAID", decidedAt: "2026-09-01T10:00:00+09:00" });
    expect(await screen.findByText("배상을 지급한 건입니다")).toBeVisible();
    expect(screen.queryByRole("button")).toBeNull();
  });
});
