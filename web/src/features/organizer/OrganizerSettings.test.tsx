import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { getOrganizerHome } from "./organizerApi";
import { OrganizerSettings } from "./OrganizerSettings";
import {
  getBusinessDetails,
  getClosing,
  renameOrganizer,
  requestAccountChange,
  requestBusinessChange,
  type BusinessDetails,
  type OrganizerClosing,
} from "./settingsApi";

vi.mock("./organizerApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./organizerApi")>()),
  getOrganizerHome: vi.fn(),
}));
vi.mock("./settingsApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./settingsApi")>()),
  getBusinessDetails: vi.fn(),
  getClosing: vi.fn(),
  renameOrganizer: vi.fn(),
  requestAccountChange: vi.fn(),
  requestBusinessChange: vi.fn(),
}));

const BUSINESS = {
  tradeName: "열두달 스튜디오",
  representativeName: "박정훈",
  businessAddress: "서울 종로구 대학로 12",
  businessPhoneNumber: "02-123-4567",
  businessRegistrationNumber: "1234567890",
};
const DETAILS: BusinessDetails = {
  organizerId: 12,
  businessStatus: "BUSINESS",
  businessInformation: BUSINESS,
  settlementAccount: { bankName: "국민은행", maskedAccountNumber: "******1234", accountHolder: "박정훈" },
};
const CLOSABLE: OrganizerClosing = { closable: true, unsettledEvents: [], openReceivable: 0 };

function renderSettings({ role = "OWNER", details = DETAILS, closing = CLOSABLE }: Partial<{
  role: "OWNER" | "OPERATOR";
  details: BusinessDetails;
  closing: OrganizerClosing;
}> = {}) {
  vi.mocked(getOrganizerHome).mockResolvedValue({
    affiliations: [{ organizerId: 12, organizerName: "극단 열두달", role, since: "2019-03-01T10:00:00+09:00" }],
    receivedInvitations: [],
    reopenableOrganizers: [],
  });
  vi.mocked(getBusinessDetails).mockResolvedValue(details);
  vi.mocked(getClosing).mockResolvedValue(closing);
  renderWithQuery(<OrganizerSettings organizerId={12} />);
}

describe("주최자 정보 · 정산 계좌", () => {
  beforeEach(() => vi.clearAllMocks());

  it("운영자가 주소로 들어오면 내용을 불러오지 않는다", async () => {
    renderSettings({ role: "OPERATOR" });

    expect(await screen.findByText("소유자만 볼 수 있습니다")).toBeVisible();
    expect(getBusinessDetails).not.toHaveBeenCalled();
  });

  it("이름을 고쳐야 바꾸기 버튼이 켜지고, 바로 바꾼다", async () => {
    vi.mocked(renameOrganizer).mockResolvedValue("열두달 프로젝트");
    renderSettings();
    const name = await screen.findByRole("textbox", { name: "이름" });
    expect(screen.getByRole("button", { name: "이름 바꾸기" })).toBeDisabled();

    await userEvent.clear(name);
    await userEvent.type(name, "열두달 프로젝트");
    await userEvent.click(screen.getByRole("button", { name: "이름 바꾸기" }));

    expect(renameOrganizer).toHaveBeenCalledWith(12, "열두달 프로젝트");
  });

  it("계좌 변경을 확인하는 중이면 요청한 계좌를 함께 보이고 또 요청할 수 없다", async () => {
    renderSettings({
      details: {
        ...DETAILS,
        businessStatus: "NON_BUSINESS",
        businessInformation: null as never,
        pendingSettlementAccountChange: {
          changeRequestId: 8,
          requestedAt: "2026-03-09T10:00:00+09:00",
          requested: { bankName: "우리은행", maskedAccountNumber: "******5678", accountHolder: "박정훈" },
        },
      },
    });

    expect(await screen.findByText("변경 확인 중")).toBeVisible();
    expect(screen.getByText("요청한 계좌 (3/9 요청)")).toBeVisible();
    expect(screen.getByText("우리은행 ******5678 · 박정훈")).toBeVisible();
    expect(screen.queryByRole("button", { name: "변경 요청" })).toBeNull();
  });

  it("사업자 정보는 지금 값에서 고쳐 보내고, 계좌는 새로 적어 보낸다", async () => {
    renderSettings();
    const [business, account] = await screen.findAllByRole("button", { name: "변경 요청" });

    await userEvent.click(business);
    const address = screen.getByRole("textbox", { name: "사업장 주소" });
    await userEvent.clear(address);
    await userEvent.type(address, "서울 마포구 와우산로 7");
    await userEvent.click(screen.getByRole("button", { name: "요청하기" }));
    expect(requestBusinessChange).toHaveBeenCalledWith(12, { ...BUSINESS, businessAddress: "서울 마포구 와우산로 7" });

    await userEvent.click(account);
    await userEvent.selectOptions(screen.getByLabelText("정산 은행"), "우리은행");
    await userEvent.type(screen.getByRole("textbox", { name: "계좌번호" }), "10025678");
    await userEvent.type(screen.getByRole("textbox", { name: "예금주" }), "박정훈");
    await userEvent.click(screen.getByRole("button", { name: "요청하기" }));
    expect(requestAccountChange).toHaveBeenCalledWith(12, { bankName: "우리은행", accountNumber: "10025678", accountHolder: "박정훈" });
  });

  it("정산이 끝나지 않은 행사나 미수금이 있으면 까닭을 보이고 닫지 못하게 한다", async () => {
    renderSettings({
      closing: { closable: false, unsettledEvents: [{ eventId: 31, title: "여름의 끝", status: "ON_SALE" }], openReceivable: 30000 },
    });

    expect(await screen.findByText(/〈여름의 끝〉 판매 중/)).toHaveTextContent("내지 않은 미수금 30,000원");
    expect(screen.getByRole("button", { name: "주최자 닫기" })).toBeDisabled();
  });

  it("닫을 수 있으면 한 번 더 묻는다", async () => {
    renderSettings();

    await userEvent.click(await screen.findByRole("button", { name: "주최자 닫기" }));

    expect(within(screen.getByRole("dialog")).getByText(/운영진 전원의 소속이 끝나고/)).toBeVisible();
  });
});
