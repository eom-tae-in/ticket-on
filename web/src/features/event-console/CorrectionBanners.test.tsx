import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { CorrectionBanners } from "./CorrectionBanners";
import { getCorrections, reportCorrectionFixed, type EventCorrection } from "./eventConsoleApi";

vi.mock("./eventConsoleApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./eventConsoleApi")>()),
  getCorrections: vi.fn(),
  reportCorrectionFixed: vi.fn(),
}));

const EVENT = { organizerId: 3, eventId: 11 };
const CORRECTION: EventCorrection = {
  correctionId: 4,
  target: "INTRODUCTION",
  content: "출연자를 고쳐 주세요",
  dueDate: "2026-03-13",
  fixed: false,
};

beforeEach(() => vi.resetAllMocks());

describe("관리자의 수정 요청 안내", () => {
  it("기한과 고칠 곳을 보이고, 수정 완료를 알리면 확인 중으로 바뀐다", async () => {
    vi.mocked(getCorrections)
      .mockResolvedValueOnce([CORRECTION])
      .mockResolvedValue([{ ...CORRECTION, fixed: true }]);
    renderWithQuery(<CorrectionBanners event={EVENT} />);
    expect(await screen.findByText("3/13 (금)까지 소개를 고쳐 주세요")).toBeVisible();
    await userEvent.click(screen.getByRole("button", { name: "수정 완료" }));

    expect(reportCorrectionFixed).toHaveBeenCalledWith(EVENT, 4);
    expect(await screen.findByText("소개 수정을 관리자가 확인하고 있습니다")).toBeVisible();
    expect(screen.queryByRole("button", { name: "수정 완료" })).toBeNull();
  });
});
