import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import * as setupApi from "./eventSetupApi";
import type { EventWizard, FloorPlan, Pricing } from "./eventSetupApi";
import { PricingStep } from "./PricingStep";

const router = vi.hoisted(() => ({ push: vi.fn(), replace: vi.fn() }));
vi.mock("next/navigation", () => ({ useRouter: () => router }));
vi.mock("./eventSetupApi", async (importOriginal) => {
  const original = await importOriginal<typeof import("./eventSetupApi")>();
  const calls = Object.fromEntries(Object.entries(original).map(([name, value]) => [name, typeof value === "function" ? vi.fn() : value]));
  return { ...calls, eventKey: original.eventKey, eventPartKey: original.eventPartKey, eventListKey: original.eventListKey };
});

const PATH = { organizerId: 12, eventId: 7 };

const WIZARD = {
  eventId: 7,
  status: "DRAFT",
  wizardProgress: { step: "PRICING", stepNumber: 4, stepCount: 7 },
  lastModifiedAt: "2020-03-09T23:14:00+09:00",
  publicAddress: "address",
  basicInformation: { title: "봄 페스티벌" },
} as EventWizard;

const FLOOR_PLAN: FloorPlan = {
  eventId: 7,
  zones: [{ zoneId: 31, kind: "QUANTITY", name: "스탠딩A", color: "#2B6FF0", basePrice: 40_000, capacity: 500 }],
  blocks: [],
};

const session = (sessionId: number, dateId: number, date: string) => ({
  sessionId,
  dateId,
  date,
  startTime: null,
  priceAdjustment: { kind: "NONE" as const },
  prices: [{ zoneId: 31, price: 40_000 }],
});

const PRICING: Pricing = {
  eventId: 7,
  zones: [{ zoneId: 31, kind: "QUANTITY", name: "스탠딩A", basePrice: 40_000 }],
  sessions: [session(101, 51, "2026-05-01"), session(102, 52, "2026-05-02"), session(103, 53, "2026-05-03")],
  earlyBirds: [],
  coupons: [],
  bundleProducts: [],
  bundleDiscountDefaults: [
    { dateCount: 2, discountRate: 3 },
    { dateCount: 3, discountRate: 7 },
    { dateCount: 4, discountRate: 10 },
  ],
};

const staffSession = (sessionId: number, date: string, staffReservedCount: number) => ({
  sessionId,
  date,
  excludedSeatIds: [],
  invitedSeatIds: [],
  notExcludableSeatIds: [],
  quantityZones: [{ zoneId: 31, staffReservedCount, invitedCount: 0, remaining: 490 }],
});

async function open(pricing: Partial<Pricing> = {}) {
  vi.mocked(setupApi.getPricing).mockResolvedValue({ ...PRICING, ...pricing });
  renderWithQuery(<PricingStep path={PATH} wizard={WIZARD} />);
  await screen.findByRole("heading", { name: "가격 · 할인" });
}

const click = (name: string) => userEvent.click(screen.getByRole("button", { name }));

describe("가격·할인 단계", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.mocked(setupApi.getFloorPlan).mockResolvedValue(FLOOR_PLAN);
    vi.mocked(setupApi.getStaffSeats).mockResolvedValue({ sessions: [staffSession(101, "2026-05-01", 10), staffSession(102, "2026-05-02", 0)] });
  });

  it("수량형 구역은 회차를 골라 관계자석 수를 정한다", async () => {
    vi.mocked(setupApi.changeStaffReservation).mockResolvedValue(undefined as never);
    await open();

    const table = within(await screen.findByRole("table", { name: "회차별 관계자석" }));
    expect(table.getByRole("row", { name: /5\/1.*10석/ })).toBeInTheDocument();
    await click("관계자석 확보하기");
    const dialog = within(screen.getByRole("dialog"));
    await userEvent.click(dialog.getByRole("checkbox", { name: "5/1 (금)" }));
    await userEvent.type(dialog.getByLabelText("관계자석 수"), "5");
    await userEvent.click(dialog.getByRole("button", { name: "확보하기" }));

    await waitFor(() => expect(setupApi.changeStaffReservation).toHaveBeenCalledWith(PATH, { zoneId: 31, count: 5, sessionIds: [102] }));
  });

  it("기본가는 칸을 벗어날 때 이름과 색, 정원을 그대로 두고 저장한다", async () => {
    vi.mocked(setupApi.changeZone).mockResolvedValue();
    await open();

    const field = screen.getByLabelText("스탠딩A 기본가 (원)");
    await userEvent.clear(field);
    await userEvent.type(field, "45000");
    await userEvent.tab();

    await waitFor(() =>
      expect(setupApi.changeZone).toHaveBeenCalledWith({ ...PATH, zoneId: 31 }, { name: "스탠딩A", color: "#2B6FF0", capacity: 500, basePrice: 45_000 }),
    );
  });

  it("기본가를 저장하지 못하면 그 칸 아래에 알리고 다음 단계로 가지 않는다", async () => {
    vi.mocked(setupApi.changeZone).mockRejectedValue(new ApiError("다시 확인해 주세요.", 400, "INVALID_INPUT", { basePrice: "1원 이상으로 입력해 주세요." }));
    await open();

    await userEvent.clear(screen.getByLabelText("스탠딩A 기본가 (원)"));
    await click("다음: 판매 설정");

    expect(await screen.findByText("1원 이상으로 입력해 주세요.")).toBeInTheDocument();
    expect(router.push).not.toHaveBeenCalled();
  });

  it("여러 회차를 한 번에 조정하고, 저장하기 전에 가격을 보인다", async () => {
    vi.mocked(setupApi.changePriceAdjustment).mockResolvedValue();
    await open();

    await click("회차 조정하기");
    const dialog = within(screen.getByRole("dialog"));
    await userEvent.click(dialog.getByRole("button", { name: "토·일 회차만 고르기" }));
    await userEvent.type(dialog.getByRole("textbox", { name: "퍼센트 (%)" }), "15");
    expect(dialog.getByText("34,000원")).toBeInTheDocument();
    await userEvent.click(dialog.getByRole("button", { name: "조정하기" }));

    await waitFor(() => expect(setupApi.changePriceAdjustment).toHaveBeenCalledTimes(2));
    expect(setupApi.changePriceAdjustment).toHaveBeenCalledWith({ ...PATH, sessionId: 103 }, { kind: "PERCENT", percent: -15 });
  });

  it("회차를 고르지 않으면 조정하지 않고 알린다", async () => {
    await open();

    await click("회차 조정하기");
    await click("조정하기");

    expect(await screen.findByText("조정할 회차를 골라 주세요.")).toBeInTheDocument();
    expect(setupApi.changePriceAdjustment).not.toHaveBeenCalled();
  });

  it("기간이 겹치는 조기예매를 알린다", async () => {
    const earlyBird = {
      earlyBirdId: 5,
      discount: { method: "RATE" as const, value: 10 },
      period: { startsAt: "2026-04-01T00:00:00+09:00", endsAt: "2026-04-08T00:00:00+09:00" },
      quantity: 30,
      claimedCount: 0,
      status: "NOT_STARTED" as const,
      singleSessionExcluded: false,
      excludedZoneIds: [],
      excludedBundleProductIds: [],
      overlappingEarlyBirdIds: [6],
    };
    await open({ earlyBirds: [earlyBird, { ...earlyBird, earlyBirdId: 6, overlappingEarlyBirdIds: [5] }] });

    expect(screen.getByRole("heading", { name: "1차 얼리버드 · 10% · 30장 · 4/1 – 4/7" })).toBeInTheDocument();
    expect(screen.getByText("2차 얼리버드와 기간이 겹칩니다")).toBeInTheDocument();
  });

  it("묶음권 할인율은 고른 날짜 수를 따르다가 직접 적으면 그 값을 쓴다", async () => {
    vi.mocked(setupApi.addBundleProduct).mockResolvedValue();
    await open();

    await click("묶음권 만들기");
    const dialog = within(screen.getByRole("dialog"));
    expect(dialog.getByLabelText("할인율 (%)")).toHaveValue("7");
    expect(dialog.getByText("111,600원~")).toBeInTheDocument();
    await userEvent.click(dialog.getByRole("checkbox", { name: "5/1 (금)" }));
    expect(dialog.getByLabelText("할인율 (%)")).toHaveValue("3");

    await userEvent.type(dialog.getByLabelText("이름"), "주말권");
    await userEvent.clear(dialog.getByLabelText("할인율 (%)"));
    await userEvent.type(dialog.getByLabelText("할인율 (%)"), "12");
    await userEvent.click(dialog.getByRole("button", { name: "만들기" }));

    await waitFor(() =>
      expect(setupApi.addBundleProduct).toHaveBeenCalledWith(PATH, { name: "주말권", dateIds: [52, 53], zoneIds: [31], discountRate: 12 }),
    );
  });

  it("지정석 행사에는 묶음권을 만들 수 없는 까닭을 보인다", async () => {
    await open({ zones: [{ zoneId: 31, kind: "DESIGNATED", name: "R석", basePrice: 40_000 }] });

    expect(screen.getByText(/이 행사는 지정석이라 회차마다 따로 예매합니다/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "묶음권 만들기" })).not.toBeInTheDocument();
  });
});
