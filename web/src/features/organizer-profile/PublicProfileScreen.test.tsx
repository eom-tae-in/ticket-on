import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { changePublicProfile, getPublicProfile, removeLogo, type OrganizerPublicProfile } from "./profileApi";
import { PublicProfileScreen } from "./PublicProfileScreen";

vi.mock("./profileApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./profileApi")>()),
  getPublicProfile: vi.fn(),
  changePublicProfile: vi.fn(),
  removeLogo: vi.fn(),
}));

const PROFILE: OrganizerPublicProfile = {
  organizerId: 12,
  introduction: "소극장 정기공연을 올립니다",
  snsLinks: ["https://instagram.com/twelve"],
  avatar: { initial: "열", paletteIndex: 0 },
};

describe("주최자 공개 정보", () => {
  beforeEach(() => vi.clearAllMocks());

  it("링크를 한 줄에 하나씩 받아 앞을 채우고, 빈 줄은 빼고 보낸다", async () => {
    vi.mocked(getPublicProfile).mockResolvedValue(PROFILE);
    vi.mocked(changePublicProfile).mockResolvedValue(PROFILE);
    renderWithQuery(<PublicProfileScreen organizerId={12} />);

    await userEvent.type(await screen.findByRole("textbox", { name: "SNS 링크" }), "\n\ntwelve.example.com");
    await userEvent.click(screen.getByRole("button", { name: "저장" }));

    expect(changePublicProfile).toHaveBeenCalledWith(12, {
      introduction: "소극장 정기공연을 올립니다",
      snsLinks: ["https://instagram.com/twelve", "https://twelve.example.com"],
    });
  });

  it("잘못된 링크는 어느 줄인지 알린다", async () => {
    vi.mocked(getPublicProfile).mockResolvedValue({ ...PROFILE, snsLinks: [] });
    vi.mocked(changePublicProfile).mockRejectedValue(
      new ApiError("입력을 확인해 주세요.", 400, "INVALID_INPUT", { "snsLinks[1]": "주소를 확인해 주세요." }),
    );
    renderWithQuery(<PublicProfileScreen organizerId={12} />);

    await userEvent.type(await screen.findByRole("textbox", { name: "SNS 링크" }), "instagram.com/twelve\n인스타 검색");
    await userEvent.click(screen.getByRole("button", { name: "저장" }));

    expect(await screen.findByText("주소를 확인해 주세요: 인스타 검색")).toBeVisible();
  });

  it("로고가 있을 때만 지울 수 있고, 지우면 첫 글자로 돌아간다", async () => {
    vi.mocked(getPublicProfile).mockResolvedValue({ ...PROFILE, logoUrl: "https://files.example.com/logo.png" });
    vi.mocked(removeLogo).mockResolvedValue(PROFILE);
    renderWithQuery(<PublicProfileScreen organizerId={12} />);

    await userEvent.click(await screen.findByRole("button", { name: "지우기" }));

    expect(await screen.findByRole("button", { name: "이미지 올리기" })).toBeVisible();
    expect(screen.queryByRole("img", { name: "지금 로고" })).toBeNull();
  });
});
