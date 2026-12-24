import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { ApplicationForm, ReopeningForm } from "./ApplicationForm";
import { getOrganizerHome, submitApplication } from "./organizerApi";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./organizerApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./organizerApi")>()),
  getMyProfile: vi.fn().mockResolvedValue({ nickname: "느린오후" }),
  getOrganizerHome: vi.fn(),
  submitApplication: vi.fn(),
}));

const fill = (label: string, text: string) => userEvent.type(screen.getByRole("textbox", { name: label }), text);

async function fillRequiredFields() {
  await fill("단체명", "연극동아리 무대뒤");
  await fill("담당자 연락처", "010-2468-1357");
  await fill("이메일", "mudaedwi@example.com");
  await fill("지난 행사 또는 계획", "학기마다 정기공연");
  await userEvent.selectOptions(screen.getByLabelText("정산 은행"), "국민은행");
  await fill("계좌번호", "12345678901234");
  await fill("예금주", "이느린");
}

describe("주최자 신청서", () => {
  beforeEach(() => {
    vi.mocked(submitApplication).mockReset();
    router.push.mockReset();
  });

  it("비사업자는 사업자 정보 없이 내고, 주소 앞을 뺀 링크는 https로 채워 보낸다", async () => {
    renderWithQuery(<ApplicationForm />);
    await fillRequiredFields();
    await fill("홈페이지·SNS 링크 (선택)", "instagram.com/mudaedwi");

    await userEvent.click(screen.getByRole("button", { name: "신청하기" }));

    expect(submitApplication).toHaveBeenCalledWith({
      organizerType: "GROUP",
      name: "연극동아리 무대뒤",
      contactPhoneNumber: "010-2468-1357",
      email: "mudaedwi@example.com",
      websiteAndSnsLinks: ["https://instagram.com/mudaedwi"],
      eventHistoryOrPlan: "학기마다 정기공연",
      businessStatus: "NON_BUSINESS",
      businessInformation: undefined,
      settlementAccount: { bankName: "국민은행", accountNumber: "12345678901234", accountHolder: "이느린" },
    });
    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/organizer"));
  });

  it("사업자는 사업자 정보 다섯 칸을 채워야 낼 수 있다", async () => {
    renderWithQuery(<ApplicationForm />);
    await fillRequiredFields();

    await userEvent.click(screen.getByRole("radio", { name: /^사업자/ }));
    expect(screen.getByRole("button", { name: "신청하기" })).toBeDisabled();
    await fill("상호", "무대뒤");
    await fill("대표자 성명", "이느린");
    await fill("사업장 주소", "서울 마포구");
    await fill("사업장 전화번호", "02-123-4567");
    await fill("사업자등록번호", "123-45-67890");

    expect(screen.getByRole("button", { name: "신청하기" })).toBeEnabled();
  });

  it("빈 링크 칸을 건너뛰어도 오류는 잘못 적은 칸 아래에 보인다", async () => {
    vi.mocked(submitApplication).mockRejectedValue(
      new ApiError("입력을 확인해 주세요.", 400, "INVALID_INPUT", { "websiteAndSnsLinks[0]": "주소를 확인해 주세요." }),
    );
    renderWithQuery(<ApplicationForm />);
    await fillRequiredFields();
    await userEvent.click(screen.getByRole("button", { name: "링크 더하기" }));
    await fill("홈페이지·SNS 링크 2", "인스타 검색");

    await userEvent.click(screen.getByRole("button", { name: "신청하기" }));

    expect(await screen.findByText("주소를 확인해 주세요.")).toBeVisible();
    expect(screen.getByRole("textbox", { name: "홈페이지·SNS 링크 2" })).toBeInvalid();
    expect(screen.getByRole("textbox", { name: "홈페이지·SNS 링크 (선택)" })).toBeValid();
  });

  it("닫은 주최자를 다시 열면 이름을 채워 두고 어느 주최자인지 함께 보낸다", async () => {
    vi.mocked(getOrganizerHome).mockResolvedValue({
      affiliations: [],
      receivedInvitations: [],
      reopenableOrganizers: [{ organizerId: 12, organizerName: "극단 열두달", closedAt: "2025-09-30T10:00:00+09:00" }],
    });
    renderWithQuery(<ReopeningForm organizerId="12" />);

    expect(await screen.findByRole("heading", { name: "극단 열두달 다시 열기" })).toBeVisible();
    expect(screen.getByRole("textbox", { name: "단체명" })).toHaveValue("극단 열두달");
    await userEvent.clear(screen.getByRole("textbox", { name: "단체명" }));
    await fillRequiredFields();
    await userEvent.click(screen.getByRole("button", { name: "신청하기" }));

    expect(submitApplication).toHaveBeenCalledWith(expect.objectContaining({ reopeningOrganizerId: 12 }));
  });
});
