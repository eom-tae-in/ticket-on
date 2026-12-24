import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { getOrganizerHome, type OrganizerHome } from "@/shared/organizer/organizerHomeApi";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { MyProfileScreen } from "./MyProfileScreen";
import { changeMyProfile } from "./profileApi";

vi.mock("@/shared/organizer/myProfileApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/organizer/myProfileApi")>()),
  getMyProfile: vi.fn().mockResolvedValue({ staffAccountId: 4, nickname: "조용한고래", avatar: { initial: "조", paletteIndex: 0 } }),
  getRandomNickname: vi.fn().mockResolvedValue("용감한사슴"),
}));
vi.mock("@/shared/organizer/organizerHomeApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/organizer/organizerHomeApi")>()),
  getOrganizerHome: vi.fn(),
}));
vi.mock("./profileApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./profileApi")>()),
  getMyParticipations: vi.fn().mockResolvedValue([
    { organizerId: 3, organizerName: "늦여름", role: "OPERATOR", startedAt: "2023-01-01T10:00:00+09:00", endedAt: "2024-02-01T10:00:00+09:00", activityEnded: true },
  ]),
  changeMyProfile: vi.fn(),
}));

function renderProfile(role?: "OWNER" | "OPERATOR") {
  const affiliations: OrganizerHome["affiliations"] = role
    ? [{ organizerId: 12, organizerName: "극단 열두달", role, since: "2019-03-01T10:00:00+09:00" }]
    : [];
  vi.mocked(getOrganizerHome).mockResolvedValue({ affiliations, receivedInvitations: [], reopenableOrganizers: [] });
  renderWithQuery(<MyProfileScreen />);
}

describe("내 프로필", () => {
  beforeEach(() => {
    vi.mocked(changeMyProfile).mockReset();
  });

  it("랜덤 닉네임으로 채워 소개와 함께 저장하고, 참여한 주최자의 기간을 보인다", async () => {
    renderProfile();
    await userEvent.click(await screen.findByRole("button", { name: "랜덤 생성" }));
    await waitFor(() => expect(screen.getByRole("textbox", { name: "닉네임" })).toHaveValue("용감한사슴"));
    await userEvent.type(screen.getByRole("textbox", { name: "한 줄 소개" }), "연출합니다");

    await userEvent.click(screen.getByRole("button", { name: "저장" }));

    expect(changeMyProfile).toHaveBeenCalledWith({ nickname: "용감한사슴", introduction: "연출합니다" });
    expect(screen.getByRole("cell", { name: "2023~2024" })).toBeVisible();
  });

  it("다른 사람이 쓰는 닉네임이면 칸 아래에 알린다", async () => {
    vi.mocked(changeMyProfile).mockRejectedValue(new ApiError("이미 쓰고 있는 닉네임입니다.", 409, "STAFF_NICKNAME_ALREADY_TAKEN", {}));
    renderProfile();

    await userEvent.click(await screen.findByRole("button", { name: "저장" }));

    expect(await screen.findByText("이미 쓰고 있는 닉네임입니다.")).toBeVisible();
    expect(screen.getByRole("textbox", { name: "닉네임" })).toBeInvalid();
  });

  it("소유자는 탈퇴할 수 없다", async () => {
    renderProfile("OWNER");
    expect(await screen.findByText(/극단 열두달의 소유자입니다/)).toBeVisible();
    expect(screen.getByRole("button", { name: "탈퇴" })).toBeDisabled();
  });

  it("소유자가 아니면 탈퇴할 수 있다", async () => {
    renderProfile("OPERATOR");
    await waitFor(() => expect(screen.getByRole("button", { name: "탈퇴" })).toBeEnabled());
  });
});
