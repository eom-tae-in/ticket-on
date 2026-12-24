import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import type { OrganizerPageContent, StaffProfile } from "./loadPages";
import { OrganizerPageView } from "./OrganizerPage";
import { snsName } from "./snsName";
import { StaffProfileView } from "./StaffProfilePage";

vi.mock("next/navigation", () => ({ useRouter: () => ({}) }));

const event = (index: number) => ({
  publicAddress: `event${index}`,
  title: `공연 ${index}`,
  firstDate: "2025-12-05",
  lastDate: "2025-12-14",
  venueName: "늘봄",
});

const organizer = (changes: Partial<OrganizerPageContent> = {}): OrganizerPageContent => ({
  organizerId: 12,
  name: "극단 열두달",
  snsLinks: [],
  avatar: { initial: "열", paletteIndex: 0 },
  closed: false,
  staff: [
    { staffAccountId: 5, nickname: "조용한고래", role: "OWNER" },
    { staffAccountId: 6, nickname: "푸른바람", role: "OPERATOR" },
  ],
  ongoingEvents: [],
  pastEvents: [],
  ...changes,
});

describe("주최자 페이지", () => {
  it("운영진은 닉네임으로 보이고 프로필로 간다. 소유자만 표시한다", () => {
    render(<OrganizerPageView organizer={organizer()} />);

    expect(screen.getByRole("link", { name: "조용한고래 · 소유자" })).toHaveAttribute("href", "/staff/5");
    expect(screen.getByRole("link", { name: "푸른바람" })).toHaveAttribute("href", "/staff/6");
    expect(screen.getByText("지금 진행 중인 행사가 없습니다.")).toBeInTheDocument();
  });

  it("지난 행사는 셋만 보이다가 더 보기를 누르면 모두 보인다", async () => {
    render(<OrganizerPageView organizer={organizer({ pastEvents: [1, 2, 3, 4, 5].map(event) })} />);

    expect(screen.queryByText("공연 4")).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "2개 더 보기" }));

    expect(screen.getByRole("link", { name: /공연 5/ })).toHaveAttribute("href", "/events/event5");
    expect(screen.queryByRole("button", { name: /더 보기/ })).not.toBeInTheDocument();
  });

  it("닫힌 주최자는 활동 종료로 보이고 지난 행사만 남는다", () => {
    render(<OrganizerPageView organizer={organizer({ closed: true, staff: [], pastEvents: [event(1)] })} />);

    expect(screen.getByText("활동 종료")).toBeInTheDocument();
    expect(screen.queryByText("진행 중")).not.toBeInTheDocument();
    expect(screen.queryByText("운영진")).not.toBeInTheDocument();
  });
});

describe("운영진 프로필", () => {
  it("지금 참여하는 곳이 먼저고, 끝난 곳은 기간과 활동 종료가 보인다", () => {
    const participation = (organizerId: number, organizerName: string, startedAt: string, endedAt?: string) => ({
      organizerId,
      organizerName,
      role: "OWNER" as const,
      startedAt,
      endedAt,
      activityEnded: Boolean(endedAt),
    });
    const profile: StaffProfile = {
      nickname: "조용한고래",
      avatar: { initial: "조", paletteIndex: 2 },
      participatedOrganizers: [
        participation(1, "극단 열두달", "2019-03-04T10:00:00+09:00"),
        participation(2, "늦여름", "2023-01-01T10:00:00+09:00", "2024-02-01T10:00:00+09:00"),
        participation(3, "사이", "2026-01-01T10:00:00+09:00"),
      ],
    };
    render(<StaffProfileView profile={profile} />);

    const rows = screen.getAllByRole("listitem").map((row) => row.textContent);
    expect(rows).toEqual(["사이소유자 · 2026~", "극단 열두달소유자 · 2019~", "늦여름활동 종료소유자 · 2023~2024"]);
  });
});

it("SNS 링크는 서비스 이름으로, 모르는 곳은 사이트 주소로 보인다", () => {
  expect(snsName("https://www.instagram.com/twelve")).toBe("인스타그램");
  expect(snsName("blog.naver.com/twelve")).toBe("네이버 블로그");
  expect(snsName("https://twelve-months.kr/about")).toBe("twelve-months.kr");
  expect(snsName("https://notx.com")).toBe("notx.com");
});
