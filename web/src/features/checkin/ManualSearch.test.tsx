import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { enterFoundTicket, getDesk, searchTickets } from "./checkinApi";
import { ManualSearch } from "./ManualSearch";

vi.mock("next/navigation", () => ({ useRouter: () => ({ replace: vi.fn(), push: vi.fn(), back: vi.fn() }) }));
vi.mock("./checkinApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./checkinApi")>()),
  getDesk: vi.fn(),
  searchTickets: vi.fn(),
  enterFoundTicket: vi.fn(),
}));
vi.mock("./signalFeedback");

async function search(name: string, lastFourDigits: string) {
  await userEvent.type(await screen.findByRole("textbox", { name: "이름" }), name);
  await userEvent.type(screen.getByRole("textbox", { name: "연락처 뒷 4자리" }), lastFourDigits);
  await userEvent.click(screen.getByRole("button", { name: "찾기" }));
}

describe("수동 검색", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(getDesk).mockResolvedValue({
      eventTitle: "늦여름 페스티벌 2026",
      idCheckRequired: false,
      staff: false,
      entrances: [{ entranceId: 1, name: "정문" }],
      selectedEntranceId: 1,
    });
    renderWithQuery(<ManualSearch />);
  });

  it("못 찾으면 전화번호 전체를 묻고, 그래도 없으면 책임자를 부르게 한다", async () => {
    vi.mocked(searchTickets)
      .mockResolvedValueOnce({
        step: "NOT_FOUND_BY_NAME",
        message: "찾지 못했습니다. 전화번호 전체로 다시 찾아볼까요?",
        asksPhoneNumber: true,
        tickets: [],
      })
      .mockResolvedValueOnce({ step: "NOT_FOUND", message: "찾지 못했습니다. 현장 책임자를 불러 주세요.", asksPhoneNumber: true, tickets: [] });

    await search("한서윤", "5678");
    await userEvent.type(await screen.findByRole("textbox", { name: "전화번호 전체" }), "01012345678");
    await userEvent.click(screen.getByRole("button", { name: "다시 찾기" }));

    expect(searchTickets).toHaveBeenLastCalledWith({ name: "한서윤", lastFourDigits: "5678", phoneNumber: "01012345678" });
    expect(await screen.findByText("현장 책임자를 불러 주세요.")).toBeVisible();
    expect(screen.queryByRole("button", { name: "티켓 없이 입장 처리" })).not.toBeInTheDocument();
  });

  it("찾은 표를 한 장씩 처리하고, 처리한 표에 입장함을 보인다", async () => {
    const ticket = { headline: "12열 7번", detail: "R석 · 8/29 19:00", entered: false };
    vi.mocked(searchTickets).mockResolvedValue({
      step: "FOUND",
      asksPhoneNumber: false,
      tickets: [
        { ...ticket, ticketId: 1, ticketNumber: "1234-1" },
        { ...ticket, ticketId: 2, ticketNumber: "1234-2" },
      ],
    });
    vi.mocked(enterFoundTicket).mockResolvedValue({ result: "ADMITTED", signal: "PASS", title: "입장 확인", canForce: false });

    await search("한서윤", "5678");
    await userEvent.click(await screen.findByRole("button", { name: "1234-2 입장 처리" }));
    expect(enterFoundTicket).toHaveBeenCalledWith(2, false);
    expect(await screen.findByText("입장 확인")).toBeVisible();

    await userEvent.click(screen.getByRole("button", { name: "찾은 티켓으로 돌아가기" }));
    expect(screen.getAllByText("입장함")).toHaveLength(1);
  });
});
