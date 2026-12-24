import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { closeEventReports, requestCorrection, takeDownPage, type EventReports } from "./adminReviewApi";
import { ReportActions } from "./ReportActions";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./adminReviewApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./adminReviewApi")>()),
  closeEventReports: vi.fn(),
  requestCorrection: vi.fn(),
  takeDownPage: vi.fn(),
}));

const REVIEW: EventReports = {
  eventId: 11,
  eventTitle: "여름의 끝",
  publicAddress: "abc",
  organizerId: 3,
  organizerName: "별빛기획",
  ownerEmail: "owner@example.com",
  eventStatus: "ON_SALE",
  correctable: true,
  pageTakenDown: false,
  reports: [],
  sessions: [{ sessionId: 1, date: "2026-03-15", startTime: "19:30", started: false, cancelled: false }],
  changes: [],
  performerNotices: [],
};

beforeEach(() => vi.resetAllMocks());

describe("신고의 조치", () => {
  it("지금 할 수 있는 조치만 보인다", () => {
    renderWithQuery(<ReportActions review={{ ...REVIEW, correctable: false, pageTakenDown: true }} />);
    expect(screen.queryByRole("radio", { name: /^수정 요청/ })).toBeNull();
    expect(screen.queryByRole("radio", { name: /^페이지 내리기/ })).toBeNull();
    // 아직 시작한 회차가 없다
    expect(screen.queryByRole("radio", { name: /^공연 지연/ })).toBeNull();
    expect(screen.getByRole("radio", { name: /^출연자 변경/ })).toBeVisible();
  });

  it("고칠 곳과 내용을 적어야 수정을 요청할 수 있다", async () => {
    renderWithQuery(<ReportActions review={REVIEW} />);
    await userEvent.click(screen.getByRole("radio", { name: /^수정 요청/ }));
    const send = screen.getByRole("button", { name: "수정 요청 보내기" });
    expect(send).toBeDisabled();
    await userEvent.selectOptions(screen.getByRole("combobox", { name: "고칠 곳" }), "소개");
    await userEvent.type(screen.getByRole("textbox", { name: "요청 내용" }), "출연자를 고쳐 주세요");
    await userEvent.click(send);

    expect(requestCorrection).toHaveBeenCalledWith(
      11,
      expect.objectContaining({ target: "INTRODUCTION", content: "출연자를 고쳐 주세요" }),
    );
    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/admin"));
  });

  it("페이지는 한 번 더 확인하고 내린다", async () => {
    renderWithQuery(<ReportActions review={REVIEW} />);
    await userEvent.click(screen.getByRole("radio", { name: /^페이지 내리기/ }));
    await userEvent.type(screen.getByRole("textbox", { name: "사유" }), "실제와 다른 공연");
    await userEvent.click(screen.getByRole("button", { name: "페이지 내리기" }));
    expect(takeDownPage).not.toHaveBeenCalled();
    const buttons = screen.getAllByRole("button", { name: "페이지 내리기" });
    await userEvent.click(buttons[buttons.length - 1]);

    expect(takeDownPage).toHaveBeenCalledWith(11, "실제와 다른 공연");
  });

  it("문제가 없으면 그 결과로 닫는다", async () => {
    renderWithQuery(<ReportActions review={REVIEW} />);
    await userEvent.click(screen.getByRole("radio", { name: /^문제 없음/ }));
    await userEvent.click(screen.getByRole("button", { name: "문제 없음으로 닫기" }));
    expect(closeEventReports).toHaveBeenCalledWith(11, "NO_PROBLEM_FOUND");
  });
});
