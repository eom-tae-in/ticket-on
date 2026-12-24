import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { verifyEmail } from "./accountApi";
import { VerifyEmail } from "./VerifyEmail";

vi.mock("./accountApi");

describe("인증 메일의 링크를 연 화면", () => {
  beforeEach(() => {
    vi.resetAllMocks();
  });

  it("인증하고 로그인으로 갈 때 가입하기 전에 보던 화면을 이어 간다", async () => {
    vi.mocked(verifyEmail).mockResolvedValue(undefined);
    render(<VerifyEmail kind="audience" token="abc" returnPath="/events/1/booking" />);

    expect(await screen.findByRole("link", { name: /로그인/ })).toHaveAttribute("href", "/login?returnPath=%2Fevents%2F1%2Fbooking");
    expect(verifyEmail).toHaveBeenCalledWith("audience", "abc");
  });

  it("링크를 쓸 수 없어 로그인이나 가입으로 돌아갈 때도 이어 간다", async () => {
    vi.mocked(verifyEmail).mockRejectedValue(new ApiError("쓸 수 없는 링크입니다", 409, "EMAIL_VERIFICATION_TOKEN_INVALID", {}));
    render(<VerifyEmail kind="audience" token="expired" returnPath="/events/1/booking" />);

    for (const link of await screen.findAllByRole("link")) {
      expect(link).toHaveAttribute("href", expect.stringContaining("returnPath=%2Fevents%2F1%2Fbooking"));
    }
  });
});
