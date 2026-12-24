import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { requestPasswordReset } from "./accountApi";
import { ForgotPasswordForm } from "./ForgotPasswordForm";

vi.mock("./accountApi");

async function send() {
  await userEvent.type(screen.getByLabelText("이메일"), "seoyun@example.com");
  await userEvent.click(screen.getByRole("button"));
}

describe("비밀번호 찾기", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    render(<ForgotPasswordForm initialKind="audience" returnPath="/events/1/booking" />);
  });

  it("로그인하려던 화면을 함께 보내, 메일의 링크로도 돌아오게 한다", async () => {
    await send();

    expect(requestPasswordReset).toHaveBeenCalledWith("audience", { email: "seoyun@example.com", returnPath: "/events/1/booking" });
    expect(await screen.findByRole("link", { name: "로그인" })).toHaveAttribute("href", "/login?returnPath=%2Fevents%2F1%2Fbooking");
  });

  it("다른 계정으로 바꿔 고르면 보던 화면을 이어 가지 않는다", async () => {
    await userEvent.click(screen.getByRole("radio", { name: /주최자 로그인/ }));
    await send();

    expect(requestPasswordReset).toHaveBeenCalledWith("staff", { email: "seoyun@example.com", returnPath: undefined });
    expect(await screen.findByRole("link", { name: "로그인" })).toHaveAttribute("href", "/organizer/login");
  });
});
