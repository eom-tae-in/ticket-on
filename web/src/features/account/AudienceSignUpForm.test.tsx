import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { signUpAudience } from "./accountApi";
import { AudienceSignUpForm } from "./AudienceSignUpForm";

vi.mock("./accountApi");

async function fillFields() {
  await userEvent.type(screen.getByLabelText("이름"), "한서윤");
  await userEvent.type(screen.getByLabelText("생년월일"), "19960509");
  await userEvent.type(screen.getByLabelText("휴대폰 번호"), "01012345678");
  await userEvent.type(screen.getByLabelText("이메일"), "seoyun@example.com");
  await userEvent.type(screen.getByLabelText("비밀번호"), "seoyun1234");
}

const agreeAll = () => userEvent.click(screen.getByRole("checkbox", { name: "필수 항목 모두 동의" }));
const submitButton = () => screen.getByRole("button", { name: "가입하기" });

describe("관객 회원가입", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    render(<AudienceSignUpForm returnPath="/events/1/booking" />);
  });

  it("칸을 다 채우고 필수 항목에 동의해야 누를 수 있다", async () => {
    await fillFields();
    expect(submitButton()).toBeDisabled();

    await agreeAll();
    expect(submitButton()).toBeEnabled();

    await userEvent.click(screen.getByRole("checkbox", { name: /만 14세 이상/ }));
    expect(submitButton()).toBeDisabled();
  });

  it("모두 동의는 광고 수신까지 동의하지 않는다. 날짜는 서버 모양으로, 보던 화면도 함께 보낸다", async () => {
    await fillFields();
    await agreeAll();
    await userEvent.click(submitButton());

    expect(signUpAudience).toHaveBeenCalledWith({
      name: "한서윤",
      birthDate: "1996-05-09",
      phoneNumber: "010-1234-5678",
      email: "seoyun@example.com",
      password: "seoyun1234",
      termsOfServiceAgreed: true,
      personalInformationCollectionAgreed: true,
      minimumAgeConfirmed: true,
      marketingAgreed: false,
      returnPath: "/events/1/booking",
    });
    expect(await screen.findByText("인증 메일을 보냈습니다")).toBeVisible();
  });

  it("이미 가입된 번호면 그 칸 아래에 알리고 초점을 옮긴다. 적은 값은 남는다", async () => {
    vi.mocked(signUpAudience).mockRejectedValue(new ApiError("이미 가입된 번호입니다.", 409, "PHONE_NUMBER_ALREADY_REGISTERED", {}));
    await fillFields();
    await agreeAll();
    await userEvent.click(submitButton());

    const phoneNumber = screen.getByLabelText("휴대폰 번호");
    expect(await screen.findByText("이미 가입된 번호입니다.")).toBeVisible();
    expect(phoneNumber).toBeInvalid();
    expect(phoneNumber).toHaveFocus();
    expect(screen.getByLabelText("이름")).toHaveValue("한서윤");
  });
});
