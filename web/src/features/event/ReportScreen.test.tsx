import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { reportEvent } from "./eventApi";
import { ReportScreen } from "./ReportScreen";

vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn(), back: vi.fn() }) }));
vi.mock("./eventApi", async (importOriginal) => ({ ...(await importOriginal<typeof import("./eventApi")>()), reportEvent: vi.fn() }));

beforeEach(() => vi.resetAllMocks());

describe("행사 신고", () => {
  it("문제를 골라야 신고할 수 있고, 내용은 비워도 된다", async () => {
    render(<ReportScreen publicAddress="abc" eventTitle="여름의 끝" />);
    expect(screen.getByRole("button", { name: "신고하기" })).toBeDisabled();
    await userEvent.click(screen.getByRole("radio", { name: "출연자 변경" }));
    await userEvent.click(screen.getByRole("button", { name: "신고하기" }));

    expect(reportEvent).toHaveBeenCalledWith("abc", { reason: "PERFORMER_CHANGE", content: null });
    expect(await screen.findByText("신고를 접수했습니다")).toBeVisible();
  });

  it("거절되면 까닭을 보이고 적은 것을 남긴다", async () => {
    vi.mocked(reportEvent).mockRejectedValue(new ApiError("이미 신고한 행사입니다.", 409, "ALREADY_REPORTED", {}));
    render(<ReportScreen publicAddress="abc" eventTitle="여름의 끝" />);
    await userEvent.click(screen.getByRole("radio", { name: "허위 정보" }));
    await userEvent.type(screen.getByRole("textbox", { name: "내용" }), "장소가 다름");
    await userEvent.click(screen.getByRole("button", { name: "신고하기" }));

    expect(await screen.findByText("이미 신고한 행사입니다.")).toBeVisible();
    expect(screen.getByRole("textbox", { name: "내용" })).toHaveValue("장소가 다름");
  });
});
