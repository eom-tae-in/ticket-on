import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { getWorkQueue, type WorkItem } from "./adminReviewApi";
import { WorkQueue } from "./WorkQueue";

vi.mock("./adminReviewApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./adminReviewApi")>()),
  getWorkQueue: vi.fn(),
}));

const application = (targetId: number, title: string, dueDate: string): WorkItem => ({
  kind: "ORGANIZER_APPLICATION",
  targetId,
  title,
  receivedAt: "2026-03-10T14:02:00+09:00",
  dueDate,
  highlighted: false,
});
const NAME_CHANGE: WorkItem = {
  kind: "ORGANIZER_NAME_CHANGE",
  targetId: 5,
  title: "극단 열두달 → 열두달 프로젝트",
  receivedAt: "2026-03-01T10:00:00+09:00",
  highlighted: false,
};

const titles = () =>
  screen
    .getAllByRole("row")
    .slice(1)
    .map((row) => within(row).getAllByRole("cell")[1].textContent);

describe("처리 목록", () => {
  beforeEach(() => vi.useFakeTimers({ toFake: ["Date"], now: new Date("2026-03-12T09:00:00+09:00") }));
  afterEach(() => vi.useRealTimers());

  it("기한이 가까운 순으로, 기한이 없는 것은 뒤에 보인다", async () => {
    vi.mocked(getWorkQueue).mockResolvedValue([
      NAME_CHANGE,
      application(3, "연극동아리 무대뒤", "2026-03-13"),
      application(4, "늦여름", "2026-03-12"),
    ]);
    renderWithQuery(<WorkQueue />);

    await screen.findByRole("table");
    expect(titles()).toEqual(["늦여름", "연극동아리 무대뒤", "극단 열두달 → 열두달 프로젝트"]);
    expect(screen.getByText("3/12 (목) · 오늘까지")).toBeVisible();
    expect(screen.getByText("3/13 (금) · 내일까지")).toBeVisible();
  });

  it("종류마다 처리 화면으로 간다", async () => {
    vi.mocked(getWorkQueue).mockResolvedValue([
      NAME_CHANGE,
      application(3, "연극동아리 무대뒤", "2026-03-13"),
      { ...NAME_CHANGE, kind: "QR_REISSUE", targetId: 12, title: "여름의 끝" },
    ]);
    renderWithQuery(<WorkQueue />);

    expect(await screen.findByRole("link", { name: "연극동아리 무대뒤" })).toHaveAttribute("href", "/admin/tasks/organizer-application/3");
    expect(screen.getByRole("link", { name: "여름의 끝" })).toHaveAttribute("href", "/admin/tasks/qr-reissue/12");
    expect(screen.getByRole("link", { name: "극단 열두달 → 열두달 프로젝트" })).toHaveAttribute(
      "href",
      "/admin/tasks/organizer-name-change/5",
    );
  });

  it("종류로 거르고, 없으면 없다고 알린다", async () => {
    vi.mocked(getWorkQueue).mockResolvedValue([application(3, "연극동아리 무대뒤", "2026-03-13")]);
    renderWithQuery(<WorkQueue />);

    await userEvent.click(await screen.findByRole("button", { name: "계좌·사업자 변경 0" }));

    expect(screen.getByText("처리할 요청이 없습니다")).toBeVisible();
  });
});
