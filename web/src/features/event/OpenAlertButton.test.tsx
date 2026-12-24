import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { OpenAlertButton } from "./OpenAlertButton";
import { cancelOpenAlert, findOpenAlert, requestOpenAlert } from "@/shared/event/openAlertApi";

vi.mock("@/shared/event/openAlertApi", () => ({ findOpenAlert: vi.fn(), requestOpenAlert: vi.fn(), cancelOpenAlert: vi.fn() }));

const OFF = /알림 설정에서 예매 오픈 알림이 꺼져 있어/;

describe("오픈 알림 받기", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(findOpenAlert).mockResolvedValue({ requested: false, receiving: true });
  });

  it("신청하면 해제로 바뀌고, 해제하면 돌아온다", async () => {
    vi.mocked(requestOpenAlert).mockResolvedValue({ requested: true, receiving: true });
    renderWithQuery(<OpenAlertButton publicAddress="abc" />);

    await userEvent.click(await screen.findByRole("button", { name: "오픈 알림 받기" }));
    expect(requestOpenAlert).toHaveBeenCalledWith("abc");
    expect(screen.queryByText(OFF)).toBeNull();

    await userEvent.click(await screen.findByRole("button", { name: "오픈 알림 해제" }));
    expect(cancelOpenAlert).toHaveBeenCalledWith("abc");
    expect(await screen.findByRole("button", { name: "오픈 알림 받기" })).toBeEnabled();
  });

  it("알림 설정이 꺼져 있으면 신청해도 가지 않는다고 알린다", async () => {
    vi.mocked(findOpenAlert).mockResolvedValue({ requested: true, receiving: false });
    renderWithQuery(<OpenAlertButton publicAddress="abc" />);

    expect(await screen.findByText(OFF)).toBeVisible();
  });

  it("그사이 예매가 열렸으면 서버의 까닭을 보인다", async () => {
    vi.mocked(requestOpenAlert).mockRejectedValue(
      new ApiError("예매 오픈을 기다리는 행사만 알림을 신청할 수 있습니다.", 409, "OPEN_ALERT_NOT_AVAILABLE", {}),
    );
    renderWithQuery(<OpenAlertButton publicAddress="abc" />);

    await userEvent.click(await screen.findByRole("button", { name: "오픈 알림 받기" }));

    expect(await screen.findByText(/예매 오픈을 기다리는 행사만/)).toBeVisible();
  });
});
