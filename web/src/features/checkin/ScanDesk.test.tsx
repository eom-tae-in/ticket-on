import { act, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { enterWithoutTicket, getDesk, getStaffNickname, scanTicket, type CheckinDesk, type EntryJudgement } from "./checkinApi";
import { ScanDesk } from "./ScanDesk";
import { playSignal } from "./signalFeedback";

const router = vi.hoisted(() => ({ replace: vi.fn() }));
const camera = vi.hoisted(() => ({ read: vi.fn() as (text: string) => void }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./checkinApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./checkinApi")>()),
  getDesk: vi.fn(),
  scanTicket: vi.fn(),
  enterWithoutTicket: vi.fn(),
  getStaffNickname: vi.fn(),
}));
vi.mock("./signalFeedback");
vi.mock("./QrCamera", () => ({
  QrCamera: ({ onRead }: { onRead: (text: string) => void }) => {
    camera.read = onRead;
    return null;
  },
}));

const DESK: CheckinDesk = {
  eventTitle: "늦여름 페스티벌 2026",
  idCheckRequired: false,
  staff: false,
  session: { date: "2026-08-29", dayNumber: 2, dayCount: 3, checkinOpensAt: "2026-08-29T11:00:00+09:00" },
  entrances: [{ entranceId: 1, name: "정문" }],
  selectedEntranceId: 1,
};
const PASS: EntryJudgement = { result: "ADMITTED", signal: "PASS", title: "입장 확인", headline: "12열 7번", canForce: false };
const ENTERED: EntryJudgement = {
  result: "ALREADY_ENTERED",
  signal: "WARNING",
  title: "이미 입장한 티켓",
  message: "최초 입장 12:41 · 정문",
  headline: "12열 7번",
  canForce: true,
};

function useScreen(wide: boolean) {
  vi.stubGlobal("matchMedia", () => ({ matches: wide, addEventListener: vi.fn(), removeEventListener: vi.fn() }));
}
const scan = (text: string) => act(async () => camera.read(text));

describe("스캔", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    useScreen(false);
    vi.mocked(getDesk).mockResolvedValue(DESK);
  });

  it("휴대폰은 결과를 닫아야 다음 QR을 찍는다. 통과하면 화면을 눌러 닫는다", async () => {
    vi.mocked(scanTicket).mockResolvedValue(PASS);
    renderWithQuery(<ScanDesk />);
    await screen.findByText("늦여름 페스티벌 2026");

    await scan("가");
    expect(screen.getByRole("alert")).toHaveTextContent("입장 확인12열 7번");
    expect(playSignal).toHaveBeenCalledWith("PASS", true);
    await scan("나");
    expect(scanTicket).toHaveBeenCalledTimes(1);

    await userEvent.click(screen.getByText("입장 확인"));
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    await scan("다");
    expect(scanTicket).toHaveBeenLastCalledWith("다", false);
  });

  it("태블릿은 결과를 보는 동안에도 다음 QR을 찍는다", async () => {
    useScreen(true);
    vi.mocked(scanTicket).mockResolvedValueOnce(PASS).mockResolvedValueOnce(ENTERED);
    renderWithQuery(<ScanDesk />);
    await screen.findByText("늦여름 페스티벌 2026");

    await scan("가");
    await scan("나");
    expect(screen.getByRole("alert")).toHaveTextContent("이미 입장한 티켓");
  });

  it("경고는 같은 QR로 그래도 입장 처리할 수 있다. 화면을 눌러서는 닫히지 않는다", async () => {
    vi.mocked(scanTicket).mockResolvedValueOnce(ENTERED).mockResolvedValueOnce({ ...PASS, title: "입장 처리했습니다" });
    renderWithQuery(<ScanDesk />);
    await screen.findByText("늦여름 페스티벌 2026");

    await scan("가");
    await userEvent.click(screen.getByText("최초 입장 12:41 · 정문"));
    await userEvent.click(screen.getByRole("button", { name: "그래도 입장 처리" }));

    expect(scanTicket).toHaveBeenLastCalledWith("가", true);
    expect(await screen.findByText("입장 처리했습니다")).toBeVisible();
  });

  it("서버에 닿지 못하면 통과로 보이지 않고, 같은 QR을 바로 다시 찍는다", async () => {
    vi.mocked(scanTicket).mockRejectedValueOnce(new ApiError("연결이 끊겼습니다.", 503, "UNAVAILABLE", {})).mockResolvedValueOnce(PASS);
    renderWithQuery(<ScanDesk />);
    await screen.findByText("늦여름 페스티벌 2026");

    await scan("가");
    expect(screen.getByRole("alert")).toHaveTextContent("확인하지 못했습니다연결이 끊겼습니다.");
    expect(playSignal).toHaveBeenCalledWith("BLOCK", true);
    await userEvent.click(screen.getByRole("button", { name: "다음 스캔" }));
    await scan("가");
    expect(screen.getByRole("alert")).toHaveTextContent("입장 확인");
  });

  it("티켓 없이 입장 처리는 운영진에게만 있다", async () => {
    renderWithQuery(<ScanDesk />);
    expect(await screen.findByRole("link", { name: "수동 검색" })).toBeVisible();
    expect(screen.queryByRole("button", { name: "티켓 없이 입장 처리" })).not.toBeInTheDocument();
  });

  it("운영진은 인원과 사유를 적어 티켓 없이 들여보낸다", async () => {
    vi.mocked(getDesk).mockResolvedValue({ ...DESK, staff: true });
    vi.mocked(getStaffNickname).mockResolvedValue("여름밤산책");
    renderWithQuery(<ScanDesk />);

    await userEvent.click(await screen.findByRole("button", { name: "티켓 없이 입장 처리" }));
    expect(await screen.findByText(/처리한 사람: 여름밤산책/)).toBeVisible();
    await userEvent.click(screen.getByRole("button", { name: "한 명 더하기" }));
    await userEvent.click(screen.getByRole("radio", { name: "기타 (직접 입력)" }));
    await userEvent.type(screen.getByRole("textbox", { name: "직접 입력" }), "결제 문자 확인");
    await userEvent.click(screen.getByRole("button", { name: "2명 입장 처리" }));

    expect(enterWithoutTicket).toHaveBeenCalledWith({ headCount: 2, reason: "OTHER", reasonDetail: "결제 문자 확인" });
    expect(await screen.findByText("티켓 없이 2명을 입장 처리했습니다")).toBeVisible();
  });

  it("입구를 고르지 않은 기기는 입구 선택으로 보낸다", async () => {
    vi.mocked(getDesk).mockResolvedValue({ ...DESK, selectedEntranceId: undefined });
    renderWithQuery(<ScanDesk />);
    await waitFor(() => expect(router.replace).toHaveBeenCalledWith("/checkin/entrance"));
  });
});
