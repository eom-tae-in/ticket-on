import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { getOrganizerHome, type OrganizerHome } from "@/shared/organizer/organizerHomeApi";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import {
  deleteEvent,
  getEventCategories,
  getEventList,
  getEventWizard,
  getFloorPlan,
  getSchedule,
  saveBasicInformation,
  saveBookingSettings,
  type EventListData,
  type EventSchedule,
  type EventWizard,
  type FloorPlan,
} from "./eventSetupApi";
import { SettingsTab } from "./SettingsTab";

const router = vi.hoisted(() => ({ push: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("@/shared/organizer/organizerHomeApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/organizer/organizerHomeApi")>()),
  getOrganizerHome: vi.fn(),
}));
vi.mock("@/shared/event/organizerEventApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/event/organizerEventApi")>()),
  getEventWizard: vi.fn(),
  getSchedule: vi.fn(),
  getFloorPlan: vi.fn(),
}));
vi.mock("./eventSetupApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("./eventSetupApi")>()),
  deleteEvent: vi.fn(),
  getEventCategories: vi.fn(),
  getEventList: vi.fn(),
  saveBasicInformation: vi.fn(),
  saveBookingSettings: vi.fn(),
}));

const PATH = { organizerId: 12, eventId: 7 };
const WIZARD = {
  eventId: 7,
  status: "ON_SALE",
  publicAddress: "abc",
  basicInformation: {
    title: "열두달 정기공연",
    type: "PERFORMANCE",
    categoryName: "연극",
    genreName: null,
    introduction: "여름이 끝나는 마지막 밤",
    venueName: "대학로 소극장",
    venueAddress: "서울 종로구",
    venueDetails: null,
    mapLink: null,
    publicContact: null,
  },
  bookingSettings: {
    visibility: "PUBLIC",
    passwordSet: false,
    bookingOpensAt: "2026-03-01T10:00:00+09:00",
    bookingCloseLeadMinutes: 60,
    checkinOpenLeadMinutes: 60,
    maxSeatsPerSelection: 4,
    ticketsPerPersonLimit: { maxTickets: 4, basis: "PER_DATE" },
    sessionChoice: "NONE",
    reentryAllowed: true,
    minimumAge: 15,
    cancellationFeeTiers: [{ fromDaysBefore: 0, deductionRatePercent: 0 }],
    cancellationPolicyStandard: true,
  },
} as unknown as EventWizard;

function listed(soldCount: number): EventListData {
  return { drafts: [], inProgress: [{ eventId: 7, soldCount, invitedCount: 0 }], past: [] } as unknown as EventListData;
}

describe("설정", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(getEventWizard).mockResolvedValue(WIZARD);
    vi.mocked(getSchedule).mockResolvedValue({ sessionMode: "TIMED", dates: [] } as unknown as EventSchedule);
    vi.mocked(getFloorPlan).mockResolvedValue({ zones: [], blocks: [] } as unknown as FloorPlan);
    vi.mocked(getEventCategories).mockResolvedValue({
      types: [{ type: "PERFORMANCE", categoryNames: ["연극"] }],
      otherCategoryName: "기타",
    } as unknown as Awaited<ReturnType<typeof getEventCategories>>);
    vi.mocked(getEventList).mockResolvedValue(listed(3));
    vi.mocked(getOrganizerHome).mockResolvedValue({ affiliations: [{ organizerId: 12, role: "OWNER" }] } as OrganizerHome);
  });

  it("예매가 열린 뒤에는 잠긴 칸을 까닭과 함께 보인다", async () => {
    renderWithQuery(<SettingsTab event={PATH} />);

    expect(await screen.findByLabelText("유형")).toBeDisabled();
    expect(screen.getByLabelText("장소")).toHaveValue("대학로 소극장 · 서울 종로구");
    expect(screen.getByLabelText("장소")).toBeDisabled();
    expect(screen.getByLabelText("예매 오픈")).toHaveValue("3/1 (일) 10:00");
    expect(screen.getByLabelText("적용 중인 규정")).toBeDisabled();
    expect(screen.getByRole("switch", { name: "재입장 허용" })).toBeDisabled();
    const ages = within(screen.getByLabelText("연령 제한")).getAllByRole("option");
    expect(ages.map((age) => age.textContent)).toEqual(["제한 없음", "만 7세 이상", "만 12세 이상", "만 15세 이상"]);
    expect(screen.getByRole("button", { name: "변경 저장" })).toBeDisabled();
  });

  it("큰 변경이면 예매자에게 알릴지 고른 뒤 저장한다", async () => {
    const changed = { ...WIZARD, basicInformation: { ...WIZARD.basicInformation, title: "겨울 정기공연" } };
    vi.mocked(saveBasicInformation)
      .mockRejectedValueOnce(
        new ApiError("알릴지 골라 주세요.", 409, "CHANGE_NOTICE_REQUIRED", {}, {
          code: "CHANGE_NOTICE_REQUIRED",
          message: "알릴지 골라 주세요.",
          fieldErrors: [],
          changes: [{ target: "TITLE", before: "열두달 정기공연", after: "겨울 정기공연" }],
          audienceCount: 312,
        } as ApiError["body"]),
      )
      .mockResolvedValueOnce(changed);
    renderWithQuery(<SettingsTab event={PATH} />);

    await userEvent.clear(await screen.findByLabelText("제목"));
    await userEvent.type(screen.getByLabelText("제목"), "겨울 정기공연");
    await userEvent.click(screen.getByRole("button", { name: "변경 저장" }));

    const dialog = await screen.findByRole("dialog", { name: "변경 사항을 예매자에게 알릴까요?" });
    expect(dialog).toHaveTextContent("예매자 312명에게 이메일과 문자가 발송됩니다.");
    expect(within(dialog).getByText("열두달 정기공연")).toBeVisible();
    await userEvent.click(within(dialog).getByRole("button", { name: "알리지 않음" }));

    await waitFor(() => expect(saveBasicInformation).toHaveBeenCalledTimes(2));
    expect(saveBasicInformation).toHaveBeenLastCalledWith(PATH, expect.objectContaining({ title: "겨울 정기공연" }), "DO_NOT_NOTIFY");
    expect(saveBookingSettings).not.toHaveBeenCalled();
    expect(await screen.findByText("저장했습니다")).toBeInTheDocument();
  });

  it("판매가 끝나면 저장 버튼을 두지 않고 칸을 모두 잠근다", async () => {
    vi.mocked(getEventWizard).mockResolvedValue({ ...WIZARD, status: "SALES_CLOSED" });
    renderWithQuery(<SettingsTab event={PATH} />);

    expect(await screen.findByLabelText("제목")).toBeDisabled();
    expect(screen.queryByRole("button", { name: "변경 저장" })).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "입구·검표 계정" })).toBeVisible();
    expect(screen.queryByRole("link", { name: "좌석·구역 고치기" })).not.toBeInTheDocument();
  });

  it("팔린 표가 없으면 소유자가 행사를 지운다", async () => {
    vi.mocked(getEventList).mockResolvedValue(listed(0));
    renderWithQuery(<SettingsTab event={PATH} />);

    await userEvent.click(await screen.findByRole("button", { name: "행사 삭제" }));
    await userEvent.click(screen.getByRole("button", { name: "삭제하기" }));

    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/organizer/12/events"));
    expect(deleteEvent).toHaveBeenCalledWith(PATH);
  });

  it("운영자에게는 행사 삭제를 보이지 않는다", async () => {
    vi.mocked(getEventList).mockResolvedValue(listed(0));
    vi.mocked(getOrganizerHome).mockResolvedValue({ affiliations: [{ organizerId: 12, role: "OPERATOR" }] } as OrganizerHome);
    renderWithQuery(<SettingsTab event={PATH} />);

    expect(await screen.findByLabelText("제목")).toBeVisible();
    expect(screen.queryByRole("button", { name: "행사 삭제" })).not.toBeInTheDocument();
  });
});
