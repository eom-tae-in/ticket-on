import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { getOAuthProviders, logIn, resendVerificationMail } from "./accountApi";
import { LoginForm } from "./LoginForm";

vi.mock("./accountApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./accountApi")>()),
  getOAuthProviders: vi.fn(),
  logIn: vi.fn(),
  resendVerificationMail: vi.fn(),
}));
vi.mock("@/shared/navigation/leaveTo", () => ({ leaveTo: vi.fn() }));

async function logInWith(email: string, password: string) {
  await userEvent.type(screen.getByLabelText("이메일"), email);
  await userEvent.type(screen.getByLabelText("비밀번호"), password);
  await userEvent.click(screen.getByRole("button", { name: "로그인" }));
}

describe("로그인", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(getOAuthProviders).mockResolvedValue([]);
  });

  it("보던 화면을 서버에 알리고, 서버가 정한 화면으로 옮긴다", async () => {
    vi.mocked(logIn).mockResolvedValue("/events/1");
    render(<LoginForm kind="audience" returnPath="/events/1" />);

    await logInWith("seoyun@example.com", "seoyun1234");

    expect(logIn).toHaveBeenCalledWith("audience", { email: "seoyun@example.com", password: "seoyun1234", returnPath: "/events/1" });
    await waitFor(() => expect(leaveTo).toHaveBeenCalledWith("/events/1"));
  });

  it("이메일 인증만 남았으면 인증 메일을 다시 받을 수 있다", async () => {
    vi.mocked(logIn).mockRejectedValue(new ApiError("이메일 인증을 마쳐야 합니다", 409, "AUDIENCE_LOGIN_EMAIL_NOT_VERIFIED", {}));
    render(<LoginForm kind="audience" />);

    await logInWith("seoyun@example.com", "seoyun1234");
    expect(await screen.findByText("이메일 인증을 마쳐야 합니다")).toBeVisible();
    await userEvent.click(screen.getByRole("button", { name: "인증 메일 다시 받기" }));

    expect(resendVerificationMail).toHaveBeenCalledWith("audience", "seoyun@example.com");
  });

  it("다른 까닭으로 실패하면 서버 문구만 보인다", async () => {
    vi.mocked(logIn).mockRejectedValue(new ApiError("이메일 또는 비밀번호가 올바르지 않습니다.", 409, "LOGIN_FAILED", {}));
    render(<LoginForm kind="staff" />);

    await logInWith("seoyun@example.com", "wrong");

    expect(await screen.findByText("이메일 또는 비밀번호가 올바르지 않습니다.")).toBeVisible();
    expect(screen.queryByRole("button", { name: "인증 메일 다시 받기" })).toBeNull();
    expect(leaveTo).not.toHaveBeenCalled();
  });

  it("서버에 키가 있는 카카오·구글 버튼만 보인다", async () => {
    vi.mocked(getOAuthProviders).mockResolvedValue(["GOOGLE"]);
    render(<LoginForm kind="audience" returnPath="/events/1" />);

    expect(await screen.findByRole("link", { name: "Google 계정으로 계속하기" })).toHaveAttribute(
      "href",
      "/api/auth/audience/oauth2/authorization/google?returnPath=%2Fevents%2F1",
    );
    expect(screen.queryByRole("link", { name: "카카오 로그인" })).toBeNull();
  });

  it("관리자에게는 가입과 비밀번호 찾기를 보이지 않는다", () => {
    render(<LoginForm kind="admin" />);

    expect(screen.queryAllByRole("link")).toHaveLength(0);
  });
});
