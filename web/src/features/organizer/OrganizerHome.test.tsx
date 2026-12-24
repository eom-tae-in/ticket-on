import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { acceptInvitation, getMyProfile, getOrganizerHome, type OrganizerHome as Home } from "./organizerApi";
import { OrganizerHome } from "./OrganizerHome";

const router = vi.hoisted(() => ({ push: vi.fn(), replace: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./organizerApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./organizerApi")>()),
  getOrganizerHome: vi.fn(),
  getMyProfile: vi.fn(),
  acceptInvitation: vi.fn(),
}));

const NOTHING: Home = { affiliations: [], receivedInvitations: [], reopenableOrganizers: [] };
const AFFILIATION = { organizerId: 12, organizerName: "극단 열두달", role: "OWNER", since: "2026-03-01T10:00:00+09:00" } as const;
const INVITATION = {
  invitationId: 51,
  organizerId: 30,
  organizerName: "늦여름",
  inviterNickname: "조용한고래",
  invitedAt: "2026-03-09T10:00:00+09:00",
  expiresAt: "2026-03-16T10:00:00+09:00",
};

function renderHome(home: Partial<Home>) {
  vi.mocked(getOrganizerHome).mockResolvedValue({ ...NOTHING, ...home });
  renderWithQuery(<OrganizerHome />);
}

describe("주최 관리 첫 화면", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(getMyProfile).mockResolvedValue({
      staffAccountId: 9,
      nickname: "느린오후",
      avatar: { initial: "느", paletteIndex: 0 },
    });
  });

  it("소속이 없으면 새로 신청하거나 받은 초대에 답하게 한다", async () => {
    renderHome({ receivedInvitations: [INVITATION] });

    expect(await screen.findByRole("link", { name: "신청서 쓰기" })).toHaveAttribute("href", "/organizer/applications/new");
    expect(screen.getByText("조용한고래(소유자)가 3/9에 보냄 · 3/16까지 수락할 수 있습니다")).toBeVisible();
  });

  it("심사 중이면 심사 중 화면만 보인다", async () => {
    renderHome({
      applicationUnderReview: { applicationId: 3, kind: "NEW", organizerName: "연극동아리 무대뒤", submittedAt: "2026-03-10T14:02:00+09:00" },
      receivedInvitations: [INVITATION],
    });

    expect(await screen.findByText(/연극동아리 무대뒤 · 3\/10 \(화\) 신청/)).toBeVisible();
    expect(screen.queryByRole("link", { name: "신청서 쓰기" })).toBeNull();
    expect(screen.queryByText("받은 초대")).toBeNull();
  });

  it("반려되면 사유를 보이고 다시 신청할 수 있다", async () => {
    renderHome({
      rejectedApplication: {
        applicationId: 3,
        kind: "NEW",
        organizerName: "연극동아리 무대뒤",
        submittedAt: "2026-03-10T14:02:00+09:00",
        rejectedAt: "2026-03-12T10:00:00+09:00",
        rejectionReason: "연락이 닿지 않음",
      },
    });

    expect(await screen.findByText("사유: 연락이 닿지 않음")).toBeVisible();
    expect(screen.getByRole("link", { name: "다시 신청" })).toHaveAttribute("href", "/organizer/applications/new");
  });

  it("닫은 주최자가 있으면 다시 열기를 신청할 수 있다", async () => {
    renderHome({ reopenableOrganizers: [{ organizerId: 12, organizerName: "극단 열두달", closedAt: "2025-09-30T10:00:00+09:00" }] });

    expect(await screen.findByRole("link", { name: "다시 열기 신청" })).toHaveAttribute("href", "/organizer/applications/new?reopen=12");
    expect(screen.getByText(/2025\.9\.30에 닫음/)).toBeVisible();
  });

  it("소속이 있으면 그 주최자의 행사 목록으로 옮긴다", async () => {
    renderHome({ affiliations: [AFFILIATION] });

    await waitFor(() => expect(router.replace).toHaveBeenCalledWith("/organizer/12/events"));
  });

  it("소속이 있어도 받은 초대가 있으면 먼저 보인다", async () => {
    renderHome({ affiliations: [AFFILIATION], receivedInvitations: [INVITATION] });

    expect(await screen.findByRole("link", { name: "내 행사 보기" })).toHaveAttribute("href", "/organizer/12/events");
    expect(screen.getByRole("button", { name: "수락" })).toBeVisible();
    expect(router.replace).not.toHaveBeenCalled();
  });

  it("초대를 수락하면 그 주최자로 간다", async () => {
    renderHome({ receivedInvitations: [INVITATION] });

    await userEvent.click(await screen.findByRole("button", { name: "수락" }));

    expect(acceptInvitation).toHaveBeenCalledWith(51);
    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/organizer/30/events"));
  });

  it("초대에 답하지 못하면 서버 문구를 보이고 목록을 새로 고친다", async () => {
    vi.mocked(acceptInvitation).mockRejectedValue(new ApiError("유효 기간이 지난 초대입니다.", 409, "STAFF_INVITATION_EXPIRED", {}));
    renderHome({ receivedInvitations: [INVITATION] });
    await screen.findByText("받은 초대");
    vi.mocked(getOrganizerHome).mockResolvedValue(NOTHING);

    await userEvent.click(screen.getByRole("button", { name: "수락" }));

    expect(await screen.findByText("유효 기간이 지난 초대입니다.")).toBeVisible();
    expect(screen.queryByText("받은 초대")).toBeNull();
    expect(router.push).not.toHaveBeenCalled();
  });
});
