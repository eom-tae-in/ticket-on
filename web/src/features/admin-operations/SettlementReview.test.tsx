import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { completeSettlement, getSettlementReview, type SettlementReview as Review } from "./operationsApi";
import { SettlementReview } from "./SettlementReview";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./operationsApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./operationsApi")>()),
  getSettlementReview: vi.fn(),
  completeSettlement: vi.fn(),
}));

const REVIEW: Review = {
  eventId: 12,
  eventTitle: "봄 정기공연",
  organizerName: "극단 새벽",
  endedOn: "2026-03-01",
  cancelled: false,
  dueDate: "2026-03-11",
  amounts: {
    sales: 1000000,
    refunds: 100000,
    netSales: 900000,
    compensation: 0,
    delayRefund: 0,
    fee: 0,
    previousReceivable: 0,
    balance: 900000,
  },
  account: { bankName: "국민은행", accountNumber: "1234567890", accountHolder: "박정훈" },
  compensationUndecided: false,
  held: false,
};

function show(changes: Partial<Review> = {}) {
  vi.mocked(getSettlementReview).mockResolvedValue({ ...REVIEW, ...changes });
  renderWithQuery(<SettlementReview eventId={12} />);
}

beforeEach(() => vi.resetAllMocks());

describe("정산 완료 처리", () => {
  it("보냈다고 확인한 금액과 계좌로 마친다", async () => {
    show();
    expect(await screen.findByRole("button", { name: "정산 완료" })).toBeDisabled();
    await userEvent.click(screen.getByRole("checkbox", { name: "위 계좌로 900,000원을 보냈습니다" }));
    await userEvent.click(screen.getByRole("button", { name: "정산 완료" }));

    expect(completeSettlement).toHaveBeenCalledWith(12, { balance: 900000, accountNumber: "1234567890" });
    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/admin/settlements"));
  });

  it("마이너스면 보내지 않고 미수금으로 남긴다", async () => {
    show({ amounts: { ...REVIEW.amounts, balance: -50000 } });
    expect(await screen.findByRole("checkbox", { name: "보내지 않고 50,000원을 미수금으로 남깁니다" })).toBeVisible();
  });

  it("그사이 금액이 바뀌었으면 확인을 풀고 다시 불러온다", async () => {
    vi.mocked(completeSettlement).mockRejectedValue(new ApiError("정산액이 바뀌었습니다.", 409, "SETTLEMENT_CHANGED", {}));
    show();
    await userEvent.click(await screen.findByRole("checkbox"));
    await userEvent.click(screen.getByRole("button", { name: "정산 완료" }));

    expect(await screen.findByText("정산액이 바뀌었습니다.")).toBeVisible();
    expect(screen.getByRole("checkbox")).not.toBeChecked();
    expect(getSettlementReview).toHaveBeenCalledTimes(2);
  });

  it.each([
    ["영구 정지한 주최자", { held: true }, "영구 정지한 주최자의 정산입니다"],
    ["불가항력 확인 전", { compensationUndecided: true }, "불가항력 확인이 끝나지 않았습니다"],
  ])("%s이면 마칠 수 없다", async (_, changes, notice) => {
    show(changes);
    expect(await screen.findByText(notice)).toBeVisible();
    expect(screen.queryByRole("button", { name: "정산 완료" })).toBeNull();
  });
});
