import type { PublicEvent } from "@/shared/event/loadEvent";
import type { SeatHold, SeatSelection } from "./seatHoldApi";

type Session = PublicEvent["sessions"][number];

/** 테스트용 회차 — 3월 14일(토) 19:30 */
export const testSession = (sessionId: number, changes: Partial<Session> = {}): Session => ({
  sessionId,
  date: "2026-03-14",
  startTime: "19:30",
  status: "ON_SALE",
  remaining: 42,
  zones: [],
  ...changes,
});

/** 테스트용 행사 — 지정석 공연 */
export const testEvent = (changes: Partial<PublicEvent> = {}): PublicEvent => ({
  serverTime: "2026-02-27T07:47:15+09:00",
  preview: false,
  status: "ON_SALE",
  publicAddress: "abc",
  title: "열두 번째 달",
  type: "PERFORMANCE",
  categoryName: "연극",
  introduction: "소개",
  venueName: "새벽 소극장",
  venueAddress: "서울",
  minimumAge: 0,
  maxSeatsPerSelection: 2,
  sessionMode: "TIMED",
  sessions: [testSession(1)],
  zones: [{ zoneId: 1, kind: "DESIGNATED", name: "R석", color: "#8E4EC6", lowestPrice: 50000, highestPrice: 50000 }],
  bundles: [],
  cancellationFeeTiers: [],
  organizerName: "극단 새벽",
  organizerId: 12,
  organizerClosed: false,
  organizerPastEventCount: 6,
  ...changes,
});

type Ticket = SeatHold["tickets"][number];

export const testTicket = (changes: Partial<Ticket> = {}): Ticket => ({
  zoneId: 1,
  regularPrice: 50000,
  price: 50000,
  awaitsRegularPriceConfirmation: false,
  ...changes,
});

/** 합계와 답을 기다리는지는 담긴 티켓에서 정해진다 */
export const testHold = (tickets: Ticket[] = [], changes: Partial<SeatHold> = {}): SeatHold => ({
  holdId: 900,
  sessionIds: [1],
  inPayment: false,
  secondsLeft: 600,
  maxTickets: 2,
  tickets,
  totalPrice: tickets.reduce((sum, { price }) => sum + price, 0),
  awaitsRegularPriceConfirmation: tickets.some((ticket) => ticket.awaitsRegularPriceConfirmation),
  ...changes,
});

type SeatState = SeatSelection["blocks"][number]["seats"][number]["state"];

/** R석 한 줄. 좌석 id는 1부터 */
export const testSelection = (...states: SeatState[]): SeatSelection => ({
  secondsLeft: 600,
  zones: [{ zoneId: 1, kind: "DESIGNATED", name: "R석", color: "#8E4EC6", regularPrice: 50000, currentPrice: 50000 }],
  blocks: [
    {
      rows: 1,
      columns: states.length,
      position: { x: 0, y: 40 },
      angleDegrees: 0,
      seats: states.map((state, index) => ({ seatId: index + 1, gridRow: 1, gridColumn: index + 1, zoneId: 1, attribute: "GENERAL", state })),
    },
  ],
});
