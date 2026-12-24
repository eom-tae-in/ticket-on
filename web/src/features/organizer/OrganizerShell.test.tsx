import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { getOrganizerHome } from "./organizerApi";
import { OrganizerShell } from "./OrganizerShell";

vi.mock("next/navigation", () => ({ useRouter: vi.fn(), usePathname: () => "/organizer/12/events" }));
vi.mock("./organizerApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./organizerApi")>()),
  getOrganizerHome: vi.fn(),
  getMyProfile: vi.fn().mockResolvedValue({ nickname: "조용한고래" }),
}));

const SINCE = "2026-03-01T10:00:00+09:00";

function renderShell(organizerId: string) {
  vi.mocked(getOrganizerHome).mockResolvedValue({
    affiliations: [
      { organizerId: 12, organizerName: "극단 열두달", role: "OWNER", since: SINCE },
      { organizerId: 30, organizerName: "늦여름", role: "OPERATOR", since: SINCE },
    ],
    receivedInvitations: [],
    reopenableOrganizers: [],
  });
  renderWithQuery(<OrganizerShell organizerId={organizerId}>본문</OrganizerShell>);
}

describe("주최자 화면 틀", () => {
  it("지금 주최자와 내 역할을 보이고, 다른 주최자로 옮길 수 있다", async () => {
    renderShell("12");

    await userEvent.click(await screen.findByRole("button", { name: /^극단 열두달\s*소유자 · 조용한고래$/ }));

    expect(screen.getByRole("link", { name: /^늦여름\s*운영자$/ })).toHaveAttribute("href", "/organizer/30/events");
    expect(screen.getByRole("link", { name: "내 행사" })).toHaveAttribute("aria-current", "page");
  });

  it("소유자 전용 메뉴는 운영자에게 보이지 않는다", async () => {
    renderShell("30");

    expect(await screen.findByRole("link", { name: "운영진" })).toHaveAttribute("href", "/organizer/30/staff");
    expect(screen.getByRole("link", { name: "내 프로필" })).toHaveAttribute("href", "/organizer/me?organizer=30");
    expect(screen.queryByRole("link", { name: "주최자 정보 · 정산 계좌" })).toBeNull();
  });

  it("소속되지 않은 주최자의 주소로 들어오면 본문을 보이지 않는다", async () => {
    renderShell("99");

    expect(await screen.findByText("이 주최자의 운영진이 아닙니다")).toBeVisible();
    expect(screen.queryByText("본문")).toBeNull();
  });
});
