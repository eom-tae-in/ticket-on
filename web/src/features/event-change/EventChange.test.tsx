import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "@/shared/api/ApiError";
import { getEventWizard, type EventWizard } from "@/shared/event/organizerEventApi";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { DelayScreen } from "./DelayScreen";
import {
  announcePerformerChange,
  cancelEvent,
  cancelSession,
  getDelay,
  getEventCancellation,
  getInterruption,
  getNewFloorPlan,
  getPerformerChange,
  getPostponementForm,
  getSessionCancellation,
  getVenueChangeForm,
  interruptPerformance,
  refundDelay,
  requestPostponement,
  requestVenueChange,
  startNewFloorPlan,
  type NewFloorPlan,
} from "./eventChangeApi";
import { EventCancelScreen } from "./EventCancelScreen";
import { InterruptionScreen } from "./InterruptionScreen";
import { PerformerChangeDialog } from "./PerformerChangeDialog";
import { PostponeScreen } from "./PostponeScreen";
import { SessionCancelDialog } from "./SessionCancelDialog";
import { VenueChangeScreen } from "./VenueChangeScreen";

const push = vi.fn();
vi.mock("next/navigation", () => ({ useRouter: () => ({ push }) }));
vi.mock("./eventChangeApi");
vi.mock("@/shared/event/organizerEventApi", async (importOriginal) => ({
  ...(await importOriginal<typeof import("@/shared/event/organizerEventApi")>()),
  getEventWizard: vi.fn(),
}));

const EVENT = { organizerId: 12, eventId: 7 };
const SESSION = { ...EVENT, sessionId: 30 };
const HOME = "/organizer/12/events/7";
const TITLE = "새벽의 끝";
const DATE = { date: "2026-03-15", startTime: "19:30" };
const IMPACT = {
  bookers: 47,
  tickets: 89,
  invitationTickets: 0,
  refundLines: [{ zoneName: "R석", count: 89, unitAmount: 40_000, total: 3_560_000 }],
  refundAmount: 3_560_000,
  compensation: 356_000,
};

beforeEach(() => {
  vi.resetAllMocks();
  vi.mocked(getEventWizard).mockResolvedValue({ basicInformation: { title: TITLE } } as EventWizard);
});

describe("회차 취소", () => {
  beforeEach(() => {
    vi.mocked(getSessionCancellation).mockResolvedValue({
      ...DATE,
      eventTitle: TITLE,
      impact: IMPACT,
      remainingElsewhere: 27,
      everyoneCanMove: false,
      outcome: "SESSIONS_REMAIN",
    });
  });

  it("연기와 비교한 뒤, 행사 이름을 적어야 취소한다", async () => {
    renderWithQuery(<SessionCancelDialog path={SESSION} />);

    expect(await screen.findByRole("dialog", { name: "3/15 (일) 19:30 회차를 취소하려고 합니다" })).toHaveTextContent("47명 (89장)");
    expect(screen.getByRole("link", { name: "연기 신청으로 가기" })).toHaveAttribute("href", `${HOME}/sessions/30/postpone`);
    await userEvent.click(screen.getByRole("button", { name: "그래도 취소하기" }));

    const submit = screen.getByRole("button", { name: "회차 취소" });
    expect(submit).toBeDisabled();
    expect(screen.getByText("3,916,000원")).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("확인을 위해 행사 이름을 적어 주세요"), TITLE);
    await userEvent.click(submit);

    expect(cancelSession).toHaveBeenCalledWith(SESSION, { cause: "ORGANIZER_CIRCUMSTANCES", explanation: null, eventTitle: TITLE });
    await waitFor(() => expect(push).toHaveBeenCalledWith(HOME));
  });

  it("불가항력이면 무슨 일이었는지 적고 배상은 더하지 않는다", async () => {
    vi.mocked(cancelSession).mockRejectedValue(new ApiError("이미 시작한 회차는 취소하거나 옮길 수 없습니다.", 409, "SESSION_ALREADY_STARTED", {}));
    renderWithQuery(<SessionCancelDialog path={SESSION} />);
    await userEvent.click(await screen.findByRole("button", { name: "그래도 취소하기" }));
    await userEvent.click(screen.getByRole("radio", { name: /불가항력/ }));
    await userEvent.type(screen.getByLabelText("확인을 위해 행사 이름을 적어 주세요"), TITLE);

    expect(screen.getByText("관리자 확인 뒤")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "회차 취소" })).toBeDisabled();
    await userEvent.type(screen.getByLabelText("무슨 일이 있었나요?"), "태풍 경보");
    await userEvent.click(screen.getByRole("button", { name: "회차 취소" }));

    expect(await screen.findByText("이미 시작한 회차는 취소하거나 옮길 수 없습니다.")).toBeInTheDocument();
    expect(push).not.toHaveBeenCalled();
  });
});

it("행사 취소는 남은 회차와 이미 공연한 회차를 나눠 알린다", async () => {
  vi.mocked(getEventCancellation).mockResolvedValue({
    eventTitle: TITLE,
    cancelledSessions: 3,
    performedSessions: 6,
    impact: IMPACT,
    outcome: "EVENT_ENDS",
  });
  renderWithQuery(<EventCancelScreen path={EVENT} />);

  expect(await screen.findByText("아직 시작하지 않은 3회차 · 티켓 89장")).toBeInTheDocument();
  expect(screen.getByRole("alert")).toHaveTextContent("이미 공연한 6회차는 그대로 정산됩니다.");
  await userEvent.type(screen.getByLabelText("확인을 위해 행사 이름을 적어 주세요"), TITLE);
  await userEvent.click(screen.getByRole("button", { name: "행사 취소" }));

  expect(cancelEvent).toHaveBeenCalledWith(EVENT, { cause: "ORGANIZER_CIRCUMSTANCES", explanation: null, eventTitle: TITLE });
});

it("공연 중단은 절반 이하로 공연했을 때만 환불한다", async () => {
  vi.mocked(getInterruption).mockResolvedValue({
    ...DATE,
    startedAt: "2026-03-15T19:30:00+09:00",
    endsAt: "2026-03-15T21:30:00+09:00",
    refundableUntil: "2026-03-15T20:30:00+09:00",
    impact: IMPACT,
  });
  renderWithQuery(<InterruptionScreen path={SESSION} />);
  const stopped = await screen.findByLabelText("멈춘 시각");
  const submit = screen.getByRole("button", { name: "89장 환불" });

  await userEvent.type(stopped, "20:40");
  expect(screen.getByText("절반 넘게 공연해 환불 대상이 아닙니다.")).toBeInTheDocument();
  expect(submit).toBeDisabled();
  await userEvent.clear(stopped);
  await userEvent.type(stopped, "20:10");
  expect(screen.getByText("120분 중 40분 공연했습니다")).toBeInTheDocument();
  await userEvent.click(submit);
  await userEvent.click(screen.getByRole("button", { name: "환불하기" }));

  expect(interruptPerformance).toHaveBeenCalledWith(SESSION, {
    stoppedAt: "2026-03-15T20:10:00+09:00",
    cause: "ORGANIZER_CIRCUMSTANCES",
    explanation: null,
  });
});

it("공연 지연은 30분 이상 늦었을 때만 환급한다", async () => {
  vi.mocked(getDelay).mockResolvedValue({
    ...DATE,
    startsAt: "2026-03-15T19:30:00+09:00",
    refundableFrom: "2026-03-15T20:00:00+09:00",
    closesAt: null,
    tickets: 88,
    absentTickets: 1,
    refundLines: [{ zoneName: "R석", count: 88, unitAmount: 4_000, total: 352_000 }],
    refundAmount: 352_000,
  });
  vi.mocked(refundDelay).mockResolvedValue({ tickets: 88, refundAmount: 352_000 });
  renderWithQuery(<DelayScreen path={SESSION} />);
  const started = await screen.findByLabelText("실제 시작");
  const submit = screen.getByRole("button", { name: "88장에 352,000원 환급" });

  await userEvent.type(started, "19:50");
  expect(submit).toBeDisabled();
  await userEvent.clear(started);
  await userEvent.type(started, "20:15");
  expect(screen.getByText("45분 늦게 시작했습니다 — 환급 대상입니다")).toBeInTheDocument();
  await userEvent.click(submit);
  await userEvent.click(screen.getByRole("button", { name: "환급하기" }));

  expect(refundDelay).toHaveBeenCalledWith(SESSION, "2026-03-15T20:15:00+09:00");
});

it("출연자 변경은 출연 칸도 함께 바꾼다", async () => {
  vi.mocked(getPerformerChange).mockResolvedValue({
    ...DATE,
    performers: "김배우",
    closesAt: "2026-03-15T19:30:00+09:00",
    bookers: 47,
    tickets: 89,
    bundleTickets: 0,
    invitations: 2,
  });
  renderWithQuery(<PerformerChangeDialog path={SESSION} />);

  await userEvent.type(await screen.findByLabelText("바뀐 내용"), "김배우 → 박배우");
  const performers = screen.getByLabelText("이 회차의 출연");
  await userEvent.clear(performers);
  await userEvent.type(performers, "박배우");
  await userEvent.click(screen.getByRole("button", { name: "알림 보내기" }));

  expect(announcePerformerChange).toHaveBeenCalledWith(SESSION, { description: "김배우 → 박배우", performers: "박배우" });
});

it("연기 신청은 새 일시와 사유를 보내고, 기다리는 신청이 있으면 막는다", async () => {
  const form = { current: { ...DATE, endTime: "21:30" }, bookingTickets: 48, invitationTickets: 0, alreadyPending: false };
  vi.mocked(getPostponementForm).mockResolvedValue(form);
  const { unmount } = renderWithQuery(<PostponeScreen path={SESSION} />);

  await userEvent.type(await screen.findByLabelText("새 날짜"), "2026-03-28");
  await userEvent.type(screen.getByLabelText("사유 (예매자에게 전달됩니다)"), "극장 설비 고장");
  await userEvent.click(screen.getByRole("button", { name: "관리자에게 신청" }));

  expect(requestPostponement).toHaveBeenCalledWith(SESSION, {
    date: "2026-03-28",
    startTime: "19:30",
    endTime: "21:30",
    reason: "극장 설비 고장",
  });
  unmount();
  vi.mocked(getPostponementForm).mockResolvedValue({ ...form, alreadyPending: true });
  renderWithQuery(<PostponeScreen path={SESSION} />);
  expect(await screen.findByText("이미 승인을 기다리는 신청이 있습니다")).toBeInTheDocument();
  expect(screen.getByRole("button", { name: "관리자에게 신청" })).toBeDisabled();
});

describe("장소 변경 신청", () => {
  const NOT_STARTED: NewFloorPlan = { draftEventId: null, zonesMatch: true, reassignment: { groups: [], shortages: [] }, zones: [] };
  const DRAWN: NewFloorPlan = {
    draftEventId: 77,
    zonesMatch: true,
    reassignment: {
      groups: [101, 102].map((ticketId, index) => ({
        invitation: index === 1,
        number: `...00${ticketId}`,
        sessionId: 30,
        session: DATE,
        zoneName: "R석",
        seats: [{ ticketId, oldSeat: `4열 ${index + 1}번`, newSeatId: index + 1, newSeat: `1열 ${index + 1}번` }],
      })),
      shortages: [],
    },
    zones: [{ zoneName: "R석", seats: [1, 2, 3].map((seatId) => ({ seatId, label: `1열 ${seatId}번` })) }],
  };

  beforeEach(() => {
    vi.mocked(getVenueChangeForm).mockResolvedValue({
      current: { name: "새벽 소극장", address: "서울 종로구 1" },
      needsApproval: true,
      sessions: [{ sessionId: 30, current: DATE, movable: true }],
      bookingTickets: 140,
      invitationTickets: 6,
      alreadyPending: false,
    });
    vi.mocked(getNewFloorPlan).mockResolvedValue(NOT_STARTED);
  });

  async function fillVenue() {
    await userEvent.type(await screen.findByLabelText("새 장소"), "소극장 물결");
    await userEvent.type(screen.getByLabelText("주소"), "서울 종로구 12");
    await userEvent.type(screen.getByLabelText("사유 (예매자에게 전달됩니다)"), "설비 고장");
  }

  it("배치가 같으면 장소와 사유, 함께 바뀌는 회차만 보낸다", async () => {
    renderWithQuery(<VenueChangeScreen path={EVENT} />);
    await fillVenue();
    await userEvent.click(screen.getByRole("checkbox", { name: "3/15 (일) 19:30" }));
    await userEvent.type(screen.getByLabelText("새 날짜"), "2026-03-16");
    await userEvent.click(screen.getByRole("button", { name: "관리자에게 신청" }));

    expect(requestVenueChange).toHaveBeenCalledWith(EVENT, {
      venueName: "소극장 물결",
      venueAddress: "서울 종로구 12",
      venueDetails: null,
      mapLink: null,
      sessions: [{ sessionId: 30, date: "2026-03-16", startTime: "19:30", endTime: null }],
      newFloorPlan: false,
      seats: null,
      reason: "설비 고장",
    });
  });

  it("배치가 다르면 새 배치도를 그려야 신청할 수 있다", async () => {
    vi.mocked(startNewFloorPlan).mockResolvedValue(77);
    renderWithQuery(<VenueChangeScreen path={EVENT} />);
    await userEvent.click(await screen.findByRole("radio", { name: /좌석 배치가 다릅니다/ }));

    expect(screen.getByRole("button", { name: "관리자에게 신청" })).toBeDisabled();
    await userEvent.click(screen.getByRole("button", { name: "배치도 그리기" }));
    await waitFor(() => expect(push).toHaveBeenCalledWith(`${HOME}/venue-change/seat-map/77`));
  });

  it("조정한 자리는 맞바꿔 함께 보낸다", async () => {
    vi.mocked(getNewFloorPlan).mockResolvedValue(DRAWN);
    renderWithQuery(<VenueChangeScreen path={EVENT} />);
    await fillVenue();
    await userEvent.click(screen.getByRole("button", { name: "…00101 3/15 (일) 19:30 좌석 조정" }));
    await userEvent.selectOptions(screen.getByLabelText("4열 1번에서 옮길 자리"), "2");
    await userEvent.click(screen.getByRole("button", { name: "마치기" }));

    const [, first, second] = within(screen.getByRole("table", { name: "좌석 재배정" })).getAllByRole("row");
    expect(first).toHaveTextContent("R석 1열 2번");
    expect(second).toHaveTextContent("초대권 …00102 1장3/15 (일) 19:30R석 4열 2번R석 1열 1번");
    await userEvent.click(screen.getByRole("button", { name: "관리자에게 신청" }));
    expect(requestVenueChange).toHaveBeenCalledWith(
      EVENT,
      expect.objectContaining({
        newFloorPlan: true,
        seats: [
          { ticketId: 101, seatId: 2 },
          { ticketId: 102, seatId: 1 },
        ],
      }),
    );
  });

  it("구역이 다르거나 자리가 모자라면 까닭을 보이고 막는다", async () => {
    vi.mocked(getNewFloorPlan).mockResolvedValue({
      ...DRAWN,
      reassignment: { groups: [], shortages: [{ sessionId: 30, session: DATE, zoneName: "R석", tickets: 52, seats: 40 }] },
    });
    renderWithQuery(<VenueChangeScreen path={EVENT} />);

    expect(await screen.findByText("3/15 (일) 19:30 R석: 티켓 52장, 좌석 40석")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "관리자에게 신청" })).toBeDisabled();
  });
});
