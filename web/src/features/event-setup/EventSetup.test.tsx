import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { EventSetup } from "./EventSetup";
import * as setupApi from "./eventSetupApi";
import type { EventWizard } from "./eventSetupApi";

const router = vi.hoisted(() => ({ push: vi.fn(), replace: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./eventSetupApi", async (importOriginal) => {
  const original = await importOriginal<typeof import("./eventSetupApi")>();
  const calls = Object.fromEntries(Object.entries(original).map(([name, value]) => [name, typeof value === "function" ? vi.fn() : value]));
  return { ...calls, eventKey: original.eventKey, eventPartKey: original.eventPartKey, eventListKey: original.eventListKey };
});

const WIZARD: EventWizard = {
  eventId: 7,
  status: "DRAFT",
  wizardProgress: { step: "PRICING", stepNumber: 4, stepCount: 7 },
  lastModifiedAt: "2020-03-09T23:14:00+09:00",
  publicAddress: "address",
  basicInformation: {
    title: "가을 정기공연",
    type: "PERFORMANCE",
    categoryName: "연극",
    introduction: "소개",
    venueName: "새벽 소극장",
    venueAddress: "대학로 12",
  },
  bookingSettings: {
    visibility: "PUBLIC",
    passwordSet: false,
    bookingCloseLeadMinutes: 60,
    checkinOpenLeadMinutes: 60,
    maxSeatsPerSelection: 4,
    sessionChoice: "NONE",
    reentryAllowed: false,
    cancellationFeeTiers: [
      { fromDaysBefore: 10, deductionRatePercent: 0 },
      { fromDaysBefore: 7, deductionRatePercent: 10 },
      { fromDaysBefore: 3, deductionRatePercent: 20 },
      { fromDaysBefore: 1, deductionRatePercent: 30 },
      { fromDaysBefore: 0, deductionRatePercent: 90 },
    ],
    cancellationPolicyStandard: true,
  },
};

describe("행사 만들기", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(setupApi.getEventWizard).mockResolvedValue(WIZARD);
    vi.mocked(setupApi.getEventCategories).mockResolvedValue({
      types: [{ type: "PERFORMANCE", categoryNames: ["연극", "뮤지컬"] }],
      otherCategoryName: "기타",
    });
    vi.mocked(setupApi.getFloorPlan).mockResolvedValue({ eventId: 7, zones: [], blocks: [] });
    vi.mocked(setupApi.getSchedule).mockResolvedValue({ eventId: 7, dates: [] });
    vi.mocked(setupApi.getPreviewPage).mockResolvedValue("/events/address?preview=token");
  });

  it("새 행사는 다음을 누를 때 만들고, 빈 첫 단계로 돌아가지 않게 주소를 바꾼다", async () => {
    vi.mocked(setupApi.createEvent).mockResolvedValue(WIZARD);
    renderWithQuery(<EventSetup organizerId="12" eventId="new" step="BASIC_INFORMATION" />);

    await userEvent.type(screen.getByLabelText("제목"), "가을 정기공연");
    await userEvent.selectOptions(await screen.findByLabelText("카테고리"), await screen.findByRole("option", { name: "연극" }));
    await userEvent.type(screen.getByLabelText("지도 링크 (선택)"), "map.kakao.com/1");
    await userEvent.click(screen.getByRole("button", { name: "다음: 회차" }));

    await waitFor(() => expect(router.replace).toHaveBeenCalledWith("/organizer/12/events/7/setup/schedule"));
    expect(setupApi.createEvent).toHaveBeenCalledExactlyOnceWith(
      12,
      expect.objectContaining({ title: "가을 정기공연", categoryName: "연극", mapLink: "https://map.kakao.com/1" }),
    );
  });

  it("저장하지 못하면 옮기지 않고 칸 아래에 알리고, 그 칸을 고치기 시작하면 지운다", async () => {
    vi.mocked(setupApi.createEvent).mockRejectedValue(new ApiError("확인해 주세요.", 400, "INVALID_INPUT", { title: "제목을 입력해 주세요." }));
    renderWithQuery(<EventSetup organizerId="12" eventId="new" step="BASIC_INFORMATION" />);

    await userEvent.click(screen.getByRole("button", { name: "다음: 회차" }));
    expect(await screen.findByText("제목을 입력해 주세요.")).toBeVisible();
    expect(router.replace).not.toHaveBeenCalled();

    await userEvent.type(screen.getByLabelText("제목"), "가");
    expect(screen.queryByText("제목을 입력해 주세요.")).not.toBeInTheDocument();
  });

  it("칸을 벗어나면 바뀐 것만 저장한다", async () => {
    vi.mocked(setupApi.saveBasicInformation).mockResolvedValue(WIZARD);
    renderWithQuery(<EventSetup organizerId="12" eventId="7" step="BASIC_INFORMATION" />);

    await userEvent.click(await screen.findByLabelText("제목"));
    await userEvent.tab();
    expect(setupApi.saveBasicInformation).not.toHaveBeenCalled();

    await userEvent.type(screen.getByLabelText("제목"), " 2");
    await userEvent.tab();
    await waitFor(() =>
      expect(setupApi.saveBasicInformation).toHaveBeenCalledExactlyOnceWith(
        { organizerId: 12, eventId: 7 },
        expect.objectContaining({ title: "가을 정기공연 2" }),
      ),
    );
  });

  it("암호 보호는 암호를 적은 뒤에 저장한다", async () => {
    vi.mocked(setupApi.saveBookingSettings).mockResolvedValue(WIZARD);
    renderWithQuery(<EventSetup organizerId="12" eventId="7" step="BOOKING_SETTINGS" />);

    await userEvent.click(await screen.findByRole("radio", { name: /^암호 보호/ }));
    expect(setupApi.saveBookingSettings).not.toHaveBeenCalled();

    await userEvent.type(screen.getByLabelText("암호"), "달빛1234");
    await userEvent.tab();
    await waitFor(() =>
      expect(setupApi.saveBookingSettings).toHaveBeenCalledWith(
        { organizerId: 12, eventId: 7 },
        expect.objectContaining({ visibility: "PASSWORD_PROTECTED", newPassword: "달빛1234" }),
      ),
    );
  });

  it("빠진 것이 있으면 판매를 시작할 수 없고 그 단계로 가는 길을 보인다", async () => {
    vi.mocked(setupApi.getSalesStartGaps).mockResolvedValue([
      { requirement: "POSTER", step: "BASIC_INFORMATION", stepNumber: 1, message: "포스터를 올려 주세요.", names: [] },
    ]);
    renderWithQuery(<EventSetup organizerId="12" eventId="7" step="REVIEW" />);

    expect(await screen.findByRole("link", { name: /포스터를 올려 주세요/ })).toHaveAttribute("href", "/organizer/12/events/7/setup/basic");
    expect(screen.getByRole("button", { name: "판매 시작" })).toBeDisabled();
  });

  it("다 갖췄으면 한 번 더 묻고 판매를 시작한다", async () => {
    vi.mocked(setupApi.getSalesStartGaps).mockResolvedValue([]);
    vi.mocked(setupApi.startSales).mockResolvedValue({ started: true, status: "ON_SALE", gaps: [] });
    renderWithQuery(<EventSetup organizerId="12" eventId="7" step="REVIEW" />);

    await screen.findByText("빠진 것이 없습니다");
    await userEvent.click(screen.getByRole("button", { name: "판매 시작" }));
    await userEvent.click(screen.getByRole("button", { name: "판매 시작하기" }));

    await waitFor(() => expect(router.push).toHaveBeenCalledWith("/organizer/12/events"));
  });

  it("판매를 시작한 행사는 회차를 따로 열어 고치고 설정으로 돌아간다", async () => {
    vi.mocked(setupApi.getEventWizard).mockResolvedValue({ ...WIZARD, status: "ON_SALE" });
    renderWithQuery(<EventSetup organizerId="12" eventId="7" step="SCHEDULE" />);

    await userEvent.click(await screen.findByRole("button", { name: "설정으로 돌아가기" }));
    expect(screen.queryByRole("button", { name: /다음:/ })).not.toBeInTheDocument();
    expect(router.push).toHaveBeenCalledWith("/organizer/12/events/7/settings");
  });

  it("판매를 시작한 행사의 기본 정보는 설정에서 고친다", async () => {
    vi.mocked(setupApi.getEventWizard).mockResolvedValue({ ...WIZARD, status: "ON_SALE" });
    renderWithQuery(<EventSetup organizerId="12" eventId="7" step="BASIC_INFORMATION" />);

    expect(await screen.findByRole("link", { name: "설정으로 가기" })).toHaveAttribute("href", "/organizer/12/events/7/settings");
  });
});
