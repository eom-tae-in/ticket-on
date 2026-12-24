import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { getMyProfile } from "@/shared/organizer/myProfileApi";
import { getOrganizerHome } from "@/shared/organizer/organizerHomeApi";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { StaffScreen } from "./StaffScreen";
import { cancelInvitation, getStaff, inviteOperator, removeOperator, transferOwnership, type StaffList } from "./staffApi";

vi.mock("@/shared/organizer/myProfileApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/organizer/myProfileApi")>()),
  getMyProfile: vi.fn(),
}));
vi.mock("@/shared/organizer/organizerHomeApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/organizer/organizerHomeApi")>()),
  getOrganizerHome: vi.fn(),
}));
vi.mock("./staffApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./staffApi")>()),
  getStaff: vi.fn(),
  inviteOperator: vi.fn(),
  cancelInvitation: vi.fn(),
  removeOperator: vi.fn(),
  transferOwnership: vi.fn(),
}));

const SINCE = "2019-03-01T10:00:00+09:00";
const OWNER = { staffAccountId: 1, nickname: "조용한고래", email: "junghoon@example.com", role: "OWNER", since: SINCE } as const;
const OPERATOR = { staffAccountId: 4, nickname: "푸른바람", email: "wind@example.com", role: "OPERATOR", since: SINCE } as const;
const INVITATION = {
  invitationId: 51,
  inviteeEmail: "dohyun@example.com",
  invitedAt: "2026-03-09T10:00:00+09:00",
  expiresAt: "2026-03-16T10:00:00+09:00",
};

function renderStaff(role: "OWNER" | "OPERATOR", staff: StaffList) {
  vi.mocked(getOrganizerHome).mockResolvedValue({
    affiliations: [{ organizerId: 12, organizerName: "극단 열두달", role, since: SINCE }],
    receivedInvitations: [],
    reopenableOrganizers: [],
  });
  vi.mocked(getMyProfile).mockResolvedValue({
    staffAccountId: role === "OWNER" ? 1 : 4,
    nickname: "",
    avatar: { initial: "", paletteIndex: 0 },
  });
  vi.mocked(getStaff).mockResolvedValue(staff);
  renderWithQuery(<StaffScreen organizerId={12} />);
}

describe("운영진 화면", () => {
  beforeEach(() => vi.clearAllMocks());

  it("소유자는 이메일과 답을 기다리는 초대를 보고, 초대를 취소할 수 있다", async () => {
    renderStaff("OWNER", { members: [OWNER, OPERATOR], invitations: [INVITATION] });

    expect(await screen.findByText("극단 열두달 · 소유자 1명 · 운영자 1명 · 초대 대기 1건")).toBeVisible();
    expect(screen.getByText("wind@example.com")).toBeVisible();
    expect(screen.getByText("3/9 초대 보냄 · 3/16까지 수락 대기")).toBeVisible();

    await userEvent.click(screen.getByRole("button", { name: "dohyun@example.com 메뉴 열기" }));
    await userEvent.click(screen.getByRole("button", { name: "초대 취소" }));
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "초대 취소" }));

    expect(cancelInvitation).toHaveBeenCalledWith(12, 51);
  });

  it("초대할 수 없는 이메일이면 까닭을 칸 아래에 보인다", async () => {
    vi.mocked(inviteOperator).mockRejectedValue(new ApiError("이미 이 주최자의 운영진입니다.", 409, "ALREADY_ORGANIZER_STAFF", {}));
    renderStaff("OWNER", { members: [OWNER], invitations: [] });

    await userEvent.click(await screen.findByRole("button", { name: "운영자 초대" }));
    await userEvent.type(screen.getByRole("textbox", { name: "이메일" }), "wind@example.com");
    await userEvent.click(screen.getByRole("button", { name: "초대 보내기" }));

    expect(inviteOperator).toHaveBeenCalledWith(12, "wind@example.com");
    expect(await screen.findByRole("textbox", { name: "이메일" })).toBeInvalid();
    expect(screen.getByText("이미 이 주최자의 운영진입니다.")).toBeVisible();
  });

  it("소유자는 운영자를 내보내고, 고른 운영자에게 소유자를 넘긴다", async () => {
    renderStaff("OWNER", { members: [OWNER, OPERATOR], invitations: [] });

    await userEvent.click(await screen.findByRole("button", { name: "푸른바람 메뉴 열기" }));
    await userEvent.click(screen.getByRole("button", { name: "내보내기" }));
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "내보내기" }));
    expect(removeOperator).toHaveBeenCalledWith(12, 4);

    await userEvent.click(screen.getByRole("button", { name: "소유자 넘기기" }));
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "소유자 넘기기" }));
    expect(transferOwnership).toHaveBeenCalledWith(12, 4);
  });

  it("운영자가 없으면 소유자를 넘길 수 없다", async () => {
    renderStaff("OWNER", { members: [OWNER], invitations: [] });

    expect(await screen.findByRole("button", { name: "소유자 넘기기" })).toBeDisabled();
  });

  it("운영자에게는 소유자의 일을 감추고, 이전 신청과 나가기를 보인다", async () => {
    renderStaff("OPERATOR", { members: [{ ...OWNER, email: null }, { ...OPERATOR, email: null }], invitations: [] });

    expect(await screen.findByRole("link", { name: "신청하기" })).toHaveAttribute("href", "/organizer/12/staff/ownership-claim");
    expect(screen.getByText(/푸른바람\s*\(나\)/)).toBeVisible();
    expect(screen.getByRole("button", { name: "나가기" })).toBeVisible();
    expect(screen.queryByRole("button", { name: "운영자 초대" })).toBeNull();
    expect(screen.queryByRole("button", { name: "소유자 넘기기" })).toBeNull();
    expect(screen.queryByRole("button", { name: /메뉴 열기/ })).toBeNull();
  });
});
