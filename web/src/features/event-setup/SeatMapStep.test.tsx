import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import * as setupApi from "./eventSetupApi";
import type { EventWizard, FloorPlan, Seat, SessionStaffSeats } from "./eventSetupApi";
import { SeatMapStep } from "./SeatMapStep";

vi.mock("next/navigation", () => ({ useRouter: () => ({ push: vi.fn(), replace: vi.fn() }) }));
vi.mock("./eventSetupApi", async (importOriginal) => {
  const original = await importOriginal<typeof import("./eventSetupApi")>();
  const calls = Object.fromEntries(Object.entries(original).map(([name, value]) => [name, typeof value === "function" ? vi.fn() : value]));
  return { ...calls, eventKey: original.eventKey, eventPartKey: original.eventPartKey, eventListKey: original.eventListKey };
});

const PATH = { organizerId: 12, eventId: 7 };

const WIZARD = {
  eventId: 7,
  status: "DRAFT",
  wizardProgress: { step: "SEATING", stepNumber: 3, stepCount: 7 },
  lastModifiedAt: "2020-03-09T23:14:00+09:00",
  publicAddress: "address",
  basicInformation: { title: "가을 정기공연" },
} as EventWizard;

const seat = (seatId: number, number: number): Seat => ({ seatId, row: 1, number, zoneId: null, attribute: "GENERAL", active: true });

const PLAN: FloorPlan = {
  eventId: 7,
  zones: [{ zoneId: 5, kind: "DESIGNATED", name: "R석", color: "#2B6FF0", basePrice: 35000 }],
  blocks: [{ blockId: 3, name: "1층", rows: 1, columns: 2, position: { x: 0, y: 0 }, angleDegrees: 0, seats: [seat(31, 1), seat(32, 2)] }],
};

const session = (sessionId: number, date: string, excludedSeatIds: number[] = []): SessionStaffSeats => ({
  sessionId,
  date,
  startTime: "19:00",
  excludedSeatIds,
  invitedSeatIds: [],
  notExcludableSeatIds: [],
  quantityZones: [],
});

function open(plan: FloorPlan = PLAN) {
  vi.mocked(setupApi.getFloorPlan).mockResolvedValue(plan);
  renderWithQuery(<SeatMapStep path={PATH} wizard={WIZARD} />);
}

describe("좌석·구역 단계", () => {
  beforeEach(() => {
    vi.resetAllMocks();
    vi.stubGlobal("matchMedia", () => ({ matches: true }));
    vi.mocked(setupApi.getStaffSeats).mockResolvedValue({ sessions: [session(101, "2027-05-08", [31]), session(102, "2027-05-09")] });
    vi.mocked(setupApi.getSeatingTemplates).mockResolvedValue([
      { template: "SMALL_THEATER", name: "소극장형", seatCount: 100, blocks: [{ name: "가운데", rows: 10, columns: 10, position: { x: 0, y: 0 }, angleDegrees: 0 }] },
    ]);
  });

  it("고른 좌석에 구역을 누르면 바로 칠하고 저장한다", async () => {
    vi.mocked(setupApi.assignSeats).mockResolvedValue(undefined as never);
    open();

    (await screen.findByRole("checkbox", { name: /^1층 1열 1번/ })).focus();
    await userEvent.keyboard(" {ArrowRight} ");
    expect(screen.getByRole("heading", { name: "선택한 좌석 2석" })).toBeInTheDocument();
    await userEvent.click(screen.getByRole("radio", { name: "R석" }));

    expect(setupApi.assignSeats).toHaveBeenCalledWith(PATH, [31, 32], 5);
  });

  it("저장하지 못하면 알리고 서버의 배치도로 되돌린다", async () => {
    vi.mocked(setupApi.activateSeats).mockRejectedValue(new ApiError("이미 판매를 시작했습니다.", 409, "EVENT_NOT_DRAFT", {}));
    open();

    (await screen.findByRole("checkbox", { name: /^1층 1열 1번/ })).focus();
    await userEvent.keyboard(" ");
    await userEvent.click(screen.getByRole("button", { name: "자리 지우기" }));

    expect(await screen.findByText("이미 판매를 시작했습니다.")).toBeInTheDocument();
    expect(await screen.findByRole("checkbox", { name: /^1층 1열 1번/ })).toBeInTheDocument();
  });

  it("한 회차만 관계자석인 좌석은 켜면 전 회차에서 빼고, 회차를 고르면 그 회차만 푼다", async () => {
    vi.mocked(setupApi.changeSeatExclusion).mockResolvedValue(undefined as never);
    open();

    (await screen.findByRole("checkbox", { name: "1층 1열 1번, 관계자석" })).focus();
    await userEvent.keyboard(" ");
    const exclusion = screen.getByRole("switch", { name: "판매 제외 (관계자석)" });
    expect(exclusion).not.toBeChecked();
    await userEvent.click(exclusion);
    expect(setupApi.changeSeatExclusion).toHaveBeenLastCalledWith(PATH, { seatIds: [31], excluded: true, sessionIds: undefined });

    await userEvent.selectOptions(screen.getByLabelText("판매 제외를 정할 회차"), "5/8 (토) 19:00");
    expect(exclusion).toBeChecked();
    await userEvent.click(exclusion);
    await waitFor(() =>
      expect(setupApi.changeSeatExclusion).toHaveBeenLastCalledWith(PATH, { seatIds: [31], excluded: false, sessionIds: [101] }),
    );
  });

  it("블록이 있을 때 템플릿을 고르면 지운다고 확인받는다", async () => {
    vi.mocked(setupApi.applySeatingTemplate).mockResolvedValue(undefined as never);
    open();

    await userEvent.click(await screen.findByRole("button", { name: "템플릿 고르기" }));
    await userEvent.click(await screen.findByRole("button", { name: /소극장형/ }));
    expect(setupApi.applySeatingTemplate).not.toHaveBeenCalled();
    await userEvent.click(screen.getByRole("button", { name: "지우고 바꾸기" }));

    await waitFor(() => expect(setupApi.applySeatingTemplate).toHaveBeenCalledWith(PATH, { template: "SMALL_THEATER", replaceBlocks: true }));
  });

  it("블록 이름이 구역 이름과 겹치면 이름 칸 아래에 알린다", async () => {
    vi.mocked(setupApi.addSeatBlock).mockRejectedValue(
      new ApiError("이미 구역 이름으로 쓰고 있습니다. 다른 이름을 입력해 주세요.", 409, "BLOCK_NAME_TAKEN_BY_ZONE", {}),
    );
    open({ ...PLAN, blocks: [] });

    await userEvent.click(await screen.findByRole("button", { name: "블록 추가" }));
    const dialog = within(screen.getByRole("dialog"));
    await userEvent.type(dialog.getByLabelText("블록 이름 (선택)"), "R석");
    await userEvent.click(dialog.getByRole("button", { name: "추가하기" }));

    await waitFor(() => expect(dialog.getByLabelText("블록 이름 (선택)")).toBeInvalid());
  });
});
