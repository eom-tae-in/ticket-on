import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { EventList } from "./EventList";
import { duplicateEvent, getEventList, type DraftEvent, type EventWizard, type ListedEvent } from "./eventSetupApi";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./eventSetupApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./eventSetupApi")>()),
  getEventList: vi.fn(),
  duplicateEvent: vi.fn(),
}));

const DRAFT: DraftEvent = {
  eventId: 7,
  title: "열두달 가을 정기공연 (가제)",
  wizardProgress: { step: "SEATING", stepNumber: 3, stepCount: 7 },
  resumeStep: "PRICING",
  lastModifiedAt: "2020-03-09T23:14:00+09:00",
  folded: false,
};
const LISTED: ListedEvent = {
  eventId: 4,
  title: "겨울 낭독극",
  status: "ON_SALE",
  venueName: "새벽 소극장",
  firstDate: "2020-03-10",
  lastDate: "2020-03-22",
  sessionCount: 7,
  sellableCount: 846,
  soldCount: 702,
  invitedCount: 38,
};

describe("내 행사", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    // jsdom에는 창을 여는 기능이 없다
    HTMLDialogElement.prototype.showModal = function () {
      this.open = true;
    };
  });

  it("작성 중 행사는 멈춘 단계의 다음부터 이어서 쓴다", async () => {
    vi.mocked(getEventList).mockResolvedValue({ drafts: [DRAFT], inProgress: [LISTED], past: [] });
    renderWithQuery(<EventList organizerId="12" />);

    expect(await screen.findByRole("link", { name: "열두달 가을 정기공연 (가제) 이어서 작성" })).toHaveAttribute(
      "href",
      "/organizer/12/events/7/setup/pricing",
    );
    expect(screen.getByText("3 / 7단계 · 좌석·구역까지 · 마지막 수정 3/9 23:14")).toBeVisible();
    const row = within(screen.getByRole("table", { name: "진행 중" })).getAllByRole("row")[1];
    expect(row).toHaveTextContent("새벽 소극장 · 7회차");
    expect(row).toHaveTextContent("702 / 846");
  });

  it("줄 메뉴에서 복제하면 복사본의 첫 단계를 연다", async () => {
    vi.mocked(getEventList).mockResolvedValue({ drafts: [], inProgress: [], past: [LISTED] });
    vi.mocked(duplicateEvent).mockResolvedValue({ eventId: 9 } as EventWizard);
    renderWithQuery(<EventList organizerId="12" />);

    await userEvent.click(await screen.findByRole("button", { name: "겨울 낭독극 메뉴" }));
    await userEvent.click(screen.getByRole("button", { name: "복제" }));
    await userEvent.click(screen.getByRole("button", { name: "복제하기" }));

    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/organizer/12/events/9/setup/basic"));
    expect(duplicateEvent).toHaveBeenCalledWith({ organizerId: 12, eventId: 4 });
  });

  it("행사가 없으면 만들기로 이끈다", async () => {
    vi.mocked(getEventList).mockResolvedValue({ drafts: [], inProgress: [], past: [] });
    renderWithQuery(<EventList organizerId="12" />);

    expect(await screen.findByRole("link", { name: "행사 만들기" })).toHaveAttribute("href", "/organizer/12/events/new/setup/basic");
  });
});
