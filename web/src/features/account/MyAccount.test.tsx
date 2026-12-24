import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { getOAuthProviders, getOAuthResult, requestPasswordReset } from "./accountApi";
import { changePhoneNumber, getMyAccount, getWithdrawalCheck, startOAuthLink, unlinkOAuth, withdraw } from "./myAccountApi";
import { MyAccountScreen } from "./MyAccountScreen";
import { WithdrawalScreen } from "./WithdrawalScreen";

vi.mock("next/navigation", () => ({ usePathname: () => "/my", useRouter: () => ({ back: vi.fn(), push: vi.fn() }) }));
vi.mock("@/shared/navigation/leaveTo", () => ({ leaveTo: vi.fn() }));
vi.mock("./accountApi");
vi.mock("./myAccountApi", async (original) => ({
  ...(await original<typeof import("./myAccountApi")>()),
  getMyAccount: vi.fn(),
  changePhoneNumber: vi.fn(),
  startOAuthLink: vi.fn(),
  unlinkOAuth: vi.fn(),
  getWithdrawalCheck: vi.fn(),
  withdraw: vi.fn(),
}));

beforeEach(() => vi.resetAllMocks());

describe("계정 정보", () => {
  beforeEach(() => {
    vi.mocked(getMyAccount).mockResolvedValue({
      name: "한서윤",
      birthDate: "1996-05-09",
      email: "seoyun@example.com",
      phoneNumber: "01012345678",
      suspended: false,
      linkedOAuthProviders: ["KAKAO"],
    });
    vi.mocked(getOAuthProviders).mockResolvedValue(["KAKAO", "GOOGLE"]);
  });

  it("다른 계정이 쓰는 번호면 까닭을 칸 아래에 보인다", async () => {
    vi.mocked(changePhoneNumber).mockRejectedValue(
      new ApiError("이미 가입된 번호입니다. 본인 번호가 맞다면 문의해 주세요.", 409, "PHONE_NUMBER_ALREADY_REGISTERED", {}),
    );
    renderWithQuery(<MyAccountScreen linkFailed={false} />);

    expect(await screen.findByText("1996. 5. 9")).toBeVisible();
    await userEvent.click(screen.getByRole("button", { name: /휴대폰/ }));
    await userEvent.type(screen.getByLabelText("휴대폰 번호"), "01099998888");
    await userEvent.click(screen.getByRole("button", { name: "바꾸기" }));

    expect(changePhoneNumber).toHaveBeenCalledWith("010-9999-8888");
    expect(await screen.findByText(/이미 가입된 번호입니다/)).toBeVisible();
    expect(screen.getByLabelText("휴대폰 번호")).toBeInvalid();
  });

  it("비밀번호는 가입한 이메일로 링크를 보내 바꾼다", async () => {
    renderWithQuery(<MyAccountScreen linkFailed={false} />);

    await userEvent.click(await screen.findByRole("button", { name: "비밀번호 바꾸기" }));
    await userEvent.click(screen.getByRole("button", { name: "메일 받기" }));

    expect(requestPasswordReset).toHaveBeenCalledWith("audience", { email: "seoyun@example.com", returnPath: "/my/account" });
    expect(await screen.findByText("비밀번호를 바꿀 링크를 보냈습니다")).toBeVisible();
  });

  it("연결 안 된 것은 연결하러 가고, 연결된 것은 묻고 해제한다. 마지막 로그인 수단이면 까닭을 알린다", async () => {
    vi.mocked(startOAuthLink).mockResolvedValue("/api/auth/audience/oauth2/authorization/google");
    vi.mocked(unlinkOAuth).mockRejectedValue(new ApiError("마지막 로그인 방법은 해제할 수 없습니다.", 409, "LAST_LOGIN_METHOD", {}));
    renderWithQuery(<MyAccountScreen linkFailed={false} />);

    await userEvent.click(await screen.findByRole("button", { name: /구글/ }));
    expect(leaveTo).toHaveBeenCalledWith("/api/auth/audience/oauth2/authorization/google");

    await userEvent.click(screen.getByRole("button", { name: /카카오/ }));
    await userEvent.click(screen.getByRole("button", { name: "연결 해제" }));
    expect(unlinkOAuth).toHaveBeenCalledWith("KAKAO");
    expect(await screen.findByText("마지막 로그인 방법은 해제할 수 없습니다.")).toBeVisible();
  });

  it("연결하지 못하고 돌아왔으면 까닭을 보인다", async () => {
    vi.mocked(getOAuthResult).mockResolvedValue({
      outcome: "FAILED",
      returnPath: "/my/account?link=done",
      error: { code: "X", message: "다른 계정에 연결된 카카오 계정입니다.", fieldErrors: [] },
    });
    renderWithQuery(<MyAccountScreen linkFailed />);

    expect(await screen.findByText("다른 계정에 연결된 카카오 계정입니다.")).toBeVisible();
  });
});

describe("회원 탈퇴", () => {
  it("공연 전 티켓이 있으면 몇 장인지와 그 예매를 보이고 막는다", async () => {
    vi.mocked(getWithdrawalCheck).mockResolvedValue({
      ticketCount: 2,
      cards: [
        {
          publicAddress: "abc",
          eventTitle: "여름의 끝",
          venueName: "늘봄",
          sessions: [{ date: "2026-03-15", startTime: "19:30", forfeited: false, cancelled: false, entered: false }],
          validTicketCount: 2,
          bookings: [],
        } as never,
      ],
    });
    renderWithQuery(<WithdrawalScreen />);

    expect(await screen.findByText("공연 전 티켓이 2장 있습니다")).toBeVisible();
    expect(screen.getByText("여름의 끝 3/15 (일) 19:30 · 2장")).toBeVisible();
    expect(screen.queryByRole("button", { name: "탈퇴하기" })).toBeNull();
  });

  it("한 번 더 묻고 탈퇴한다", async () => {
    vi.mocked(getWithdrawalCheck).mockResolvedValue({ ticketCount: 0, cards: [] });
    renderWithQuery(<WithdrawalScreen />);

    await userEvent.click(await screen.findByRole("button", { name: "탈퇴하기" }));
    expect(withdraw).not.toHaveBeenCalled();
    await userEvent.click(screen.getAllByRole("button", { name: "탈퇴하기" }).at(-1)!);

    expect(withdraw).toHaveBeenCalledOnce();
    expect(await screen.findByText("탈퇴했습니다")).toBeVisible();
  });
});
