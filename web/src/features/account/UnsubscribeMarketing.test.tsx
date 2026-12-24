import { screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { unsubscribeMarketing } from "./accountApi";
import { UnsubscribeMarketing } from "./UnsubscribeMarketing";

vi.mock("./accountApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./accountApi")>()),
  unsubscribeMarketing: vi.fn(),
}));

beforeEach(() => vi.resetAllMocks());

describe("마케팅 수신 거부", () => {
  it("열자마자 처리하고 처리한 날을 보인다", async () => {
    vi.mocked(unsubscribeMarketing).mockResolvedValue("2026-03-10");
    renderWithQuery(<UnsubscribeMarketing unsubscribeKey="key" />);
    expect(await screen.findByText("신규 행사 소식을 더 보내지 않습니다")).toBeVisible();
    expect(screen.getByText(/3월 10일 \(화\)에 처리했습니다/)).toBeVisible();
    expect(unsubscribeMarketing).toHaveBeenCalledWith("key");
  });

  it("틀린 링크면 다시 시도하게 하지 않고 알린다", async () => {
    vi.mocked(unsubscribeMarketing).mockRejectedValue(new ApiError("쓸 수 없는 수신 거부 링크입니다.", 404, "NOT_FOUND", {}));
    renderWithQuery(<UnsubscribeMarketing unsubscribeKey="wrong" />);
    expect(await screen.findByText("쓸 수 없는 수신 거부 링크입니다.")).toBeVisible();
    expect(screen.queryByRole("button")).toBeNull();
  });
});
