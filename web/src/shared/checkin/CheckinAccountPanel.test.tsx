import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { CheckinAccountPanel } from "./CheckinAccountPanel";
import { getCheckinAccount, issueCheckinAccount, reissueCheckinPassword } from "./checkinSetupApi";

vi.mock("./checkinSetupApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./checkinSetupApi")>()),
  getCheckinAccount: vi.fn(),
  issueCheckinAccount: vi.fn(),
  reissueCheckinPassword: vi.fn(),
}));

const EVENT = { organizerId: 12, eventId: 7 };

describe("검표 계정", () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });

  it("만들면 비밀번호를 그때만 보인다", async () => {
    vi.mocked(getCheckinAccount).mockResolvedValueOnce({ sessionToday: false }).mockResolvedValue({ loginId: "gate-482913", sessionToday: false });
    vi.mocked(issueCheckinAccount).mockResolvedValue({ loginId: "gate-482913", password: "4827193055" });
    renderWithQuery(<CheckinAccountPanel event={EVENT} />);

    await userEvent.click(await screen.findByRole("button", { name: "검표 계정 만들기" }));
    expect(await screen.findByLabelText("비밀번호")).toHaveValue("4827193055");
    expect(screen.getByLabelText("아이디")).toHaveValue("gate-482913");
    expect(screen.getByText("비밀번호는 지금만 보입니다")).toBeVisible();
  });

  it("오늘 공연이 있으면 기기가 모두 끊긴다고 알리고 재발급한다", async () => {
    vi.mocked(getCheckinAccount).mockResolvedValue({ loginId: "gate-482913", sessionToday: true });
    vi.mocked(reissueCheckinPassword).mockResolvedValue({ loginId: "gate-482913", password: "1111122222" });
    renderWithQuery(<CheckinAccountPanel event={EVENT} />);

    await userEvent.click(await screen.findByRole("button", { name: "비밀번호 재발급" }));
    expect(screen.getByText("오늘 공연이 있습니다. 재발급하면 입구에서 쓰는 기기가 모두 로그아웃됩니다.")).toBeVisible();
    expect(reissueCheckinPassword).not.toHaveBeenCalled();
    await userEvent.click(screen.getByRole("button", { name: "재발급" }));
    expect(await screen.findByLabelText("비밀번호")).toHaveValue("1111122222");
  });
});
