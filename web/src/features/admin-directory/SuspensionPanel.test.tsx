import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { useIsSuperAdmin } from "@/shared/admin/useAdminAccount";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { getOrganizerSuspension, suspendOrganizer, type OrganizerSuspension } from "./directoryApi";
import { SuspensionPanel } from "./SuspensionPanel";

vi.mock("@/shared/admin/useAdminAccount", () => ({ useIsSuperAdmin: vi.fn() }));
vi.mock("./directoryApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./directoryApi")>()),
  getOrganizerSuspension: vi.fn(),
  suspendOrganizer: vi.fn(),
}));

const SUSPENSION: OrganizerSuspension = {
  organizerId: 3,
  organizerName: "별빛기획",
  past: [],
  events: [
    { eventId: 11, title: "여름의 끝", status: "ON_SALE", salesHeld: false, bookers: 40, allBookers: 55 },
    { eventId: 12, title: "겨울 낭독회", status: "SALES_CLOSED", salesHeld: false, bookers: 8, allBookers: 8 },
    { eventId: 13, title: "봄 콘서트", status: "ENDED", salesHeld: false, bookers: 0, allBookers: 30 },
  ],
  operators: [{ staffAccountId: 7, nickname: "무대감독", email: "stage@example.com" }],
};

function show(changes: Partial<OrganizerSuspension> = {}) {
  vi.mocked(getOrganizerSuspension).mockResolvedValue({ ...SUSPENSION, ...changes });
  renderWithQuery(<SuspensionPanel organizerId={3} status="ACTIVE" />);
}

async function open(stage: RegExp) {
  await userEvent.click(await screen.findByRole("radio", { name: stage }));
  await userEvent.click(screen.getByRole("button", { name: "다음" }));
  return within(screen.getByRole("dialog"));
}

beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(useIsSuperAdmin).mockReturnValue(true);
});

describe("주최자 정지", () => {
  it("판매 중단은 팔고 있는 행사만 대상이고, 뺀 행사는 보내지 않는다", async () => {
    show();
    const dialog = await open(/^2/);
    expect(dialog.queryByRole("checkbox", { name: /겨울 낭독회/ })).toBeNull();
    await userEvent.click(dialog.getByRole("checkbox", { name: /여름의 끝/ }));
    await userEvent.type(dialog.getByRole("textbox", { name: "사유" }), "확인이 필요함");
    await userEvent.click(dialog.getByRole("button", { name: "정지하기" }));

    expect(suspendOrganizer).toHaveBeenCalledWith(
      3,
      expect.objectContaining({ stage: "SALES_STOPPED", eventIds: [], organizerName: null }),
    );
  });

  it("전원 환불은 고른 행사의 예매자 수를 단추에 보이고, 지난 회차까지 고르면 끝난 행사도 센다", async () => {
    show();
    const dialog = await open(/^3/);
    expect(dialog.getByRole("button", { name: "48명 전원 환불 실행" })).toBeVisible();

    await userEvent.click(dialog.getByRole("checkbox", { name: /지난 회차도 환불/ }));
    expect(dialog.getByRole("button", { name: "93명 전원 환불 실행" })).toBeVisible();

    await userEvent.click(dialog.getByRole("checkbox", { name: /봄 콘서트/ }));
    expect(dialog.getByRole("button", { name: "63명 전원 환불 실행" })).toBeVisible();
  });

  it("주최자명을 틀리게 적으면 그 칸에 알리고 창을 닫지 않는다", async () => {
    vi.mocked(suspendOrganizer).mockRejectedValue(
      new ApiError("주최자명이 다릅니다. 그대로 입력해 주세요.", 409, "ORGANIZER_NAME_MISMATCH", {}),
    );
    show();
    const dialog = await open(/^4/);
    await userEvent.click(dialog.getByRole("checkbox", { name: /무대감독/ }));
    await userEvent.type(dialog.getByRole("textbox", { name: /주최자명/ }), "별빛");
    await userEvent.click(dialog.getByRole("button", { name: "48명 전원 환불 실행" }));

    expect(suspendOrganizer).toHaveBeenCalledWith(
      3,
      expect.objectContaining({ stage: "PERMANENT", organizerName: "별빛", accompliceStaffIds: [7] }),
    );
    await waitFor(() => expect(dialog.getByRole("textbox", { name: /주최자명/ })).toBeInvalid());
  });

  it("영구 정지는 최고 관리자만 고를 수 있다", async () => {
    vi.mocked(useIsSuperAdmin).mockReturnValue(false);
    show();
    expect(await screen.findByRole("radio", { name: /^4/ })).toBeDisabled();
  });

  it("정지 중이면 지금보다 낮은 단계는 고를 수 없다", async () => {
    show({ current: { stage: "SALES_STOPPED", reason: "신고가 이어짐", suspendedAt: "2026-03-12T10:00:00+09:00" } });
    expect(await screen.findByText(/신고가 이어짐/)).toBeVisible();
    expect(screen.getByRole("button", { name: "정지 해제" })).toBeVisible();
    expect(screen.queryByRole("radio", { name: /^1/ })).toBeNull();
  });
});
