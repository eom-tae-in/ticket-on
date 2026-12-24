import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import {
  approveApplication,
  getApplicationReview,
  rejectApplication,
  turnIntoReopening,
  type ApplicationReview as Review,
} from "./adminReviewApi";
import { ApplicationReview } from "./ApplicationReview";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./adminReviewApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./adminReviewApi")>()),
  getApplicationReview: vi.fn(),
  approveApplication: vi.fn(),
  rejectApplication: vi.fn(),
  turnIntoReopening: vi.fn(),
}));

const REVIEW: Review = {
  applicationId: 3,
  kind: "NEW",
  organizerId: 12,
  applicantStaffAccountId: 5,
  applicantNickname: "느린오후",
  applicantSignedUpAt: "2026-03-08T09:00:00+09:00",
  status: "UNDER_REVIEW",
  submittedAt: "2026-03-10T14:02:00+09:00",
  reviewDueDate: "2026-03-13",
  form: {
    organizerType: "GROUP",
    name: "연극동아리 무대뒤",
    contactPhoneNumber: "010-2468-1357",
    email: "mudaedwi@example.com",
    websiteAndSnsLinks: ["https://instagram.com/mudaedwi"],
    eventHistoryOrPlan: "학기마다 정기공연",
    businessStatus: "NON_BUSINESS",
    settlementAccount: { bankName: "국민은행", maskedAccountNumber: "******7788", accountHolder: "이느린" },
  },
  checklist: [
    { item: "CONTACT_REACHED_BY_PHONE", label: "연락처로 통화 확인" },
    { item: "EVENT_PLAN_IS_CONCRETE", label: "행사 계획이 구체적임" },
  ],
  rejectionReasonTemplates: ["연락이 닿지 않음", "정보가 부족함"],
  similarClosedOrganizers: [],
};

function renderReview(review: Partial<Review> = {}) {
  vi.mocked(getApplicationReview).mockResolvedValue({ ...REVIEW, ...review });
  renderWithQuery(<ApplicationReview applicationId={3} />);
}

describe("주최자 신청 심사", () => {
  beforeEach(() => vi.resetAllMocks());

  it("체크리스트를 모두 확인해야 승인할 수 있다", async () => {
    renderReview();

    await userEvent.click(await screen.findByLabelText("연락처로 통화 확인"));
    expect(screen.getByRole("button", { name: "승인" })).toBeDisabled();
    await userEvent.click(screen.getByLabelText("행사 계획이 구체적임"));
    await userEvent.click(screen.getByRole("button", { name: "승인" }));

    expect(approveApplication).toHaveBeenCalledWith(3);
    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/admin"));
  });

  it("직접 적은 사유로 반려한다", async () => {
    renderReview();

    expect(await screen.findByRole("button", { name: "반려" })).toBeDisabled();
    await userEvent.selectOptions(screen.getByLabelText("반려 사유 (반려할 때)"), "직접 입력");
    expect(screen.getByRole("button", { name: "반려" })).toBeDisabled();
    await userEvent.type(screen.getByLabelText("사유"), "단체 이름을 확인할 수 없음");
    await userEvent.click(screen.getByRole("button", { name: "반려" }));

    expect(rejectApplication).toHaveBeenCalledWith(3, "단체 이름을 확인할 수 없음");
  });

  it("다른 관리자가 먼저 처리했으면 서버 문구를 보인다", async () => {
    vi.mocked(rejectApplication).mockRejectedValue(new ApiError("이미 심사를 마친 신청입니다.", 409, "APPLICATION_ALREADY_REVIEWED", {}));
    renderReview();

    await userEvent.selectOptions(await screen.findByLabelText("반려 사유 (반려할 때)"), "정보가 부족함");
    await userEvent.click(screen.getByRole("button", { name: "반려" }));

    expect(await screen.findByText("이미 심사를 마친 신청입니다.")).toBeVisible();
    expect(router.push).not.toHaveBeenCalled();
  });

  it("같은 소유자나 단체명의 닫힌 주최자가 있으면 다시 열기 신청으로 돌릴 수 있다", async () => {
    renderReview({ similarClosedOrganizers: [{ organizerId: 8, organizerName: "극단 봄날", sameOwner: true, sameName: false }] });

    expect(await screen.findByRole("link", { name: "극단 봄날" })).toHaveAttribute("href", "/admin/organizers/8");
    await userEvent.click(screen.getByRole("button", { name: "다시 열기로 돌리기" }));
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "다시 열기로 돌리기" }));

    expect(turnIntoReopening).toHaveBeenCalledWith(3, 8);
  });

  it("이미 처리한 신청에는 승인과 반려 버튼이 없다", async () => {
    renderReview({ status: "REJECTED", reviewedAt: "2026-03-12T10:00:00+09:00", rejectionReason: "연락이 닿지 않음" });

    expect(await screen.findByText("사유: 연락이 닿지 않음")).toBeVisible();
    expect(screen.queryByRole("button")).toBeNull();
  });
});
