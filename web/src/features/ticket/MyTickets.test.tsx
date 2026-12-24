import { cleanup, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { renderWithQuery } from "@/shared/test/renderWithQuery";
import { MyTicketsScreen } from "./MyTicketsScreen";
import { getBookingHistory, getTicketQr, type EventCard, type QrTicket, type TicketLine } from "./ticketApi";
import { TicketScreen } from "./TicketScreen";

vi.mock("next/navigation", () => ({ usePathname: () => "/tickets", useRouter: () => ({}) }));
vi.mock("./ticketApi");

const session = { date: "2026-03-15", startTime: "19:30", forfeited: false, cancelled: false, entered: false };
const line = (changes: Partial<TicketLine> = {}): TicketLine => ({
  ticketId: 77,
  label: "R석 4열 5번",
  number: "0091-1",
  price: 40000,
  discountKind: "NONE",
  status: "VALID",
  statusLabel: "유효",
  showsQr: true,
  sessions: [session],
  forfeitedDays: [],
  forfeitableDates: [],
  ...changes,
});
const card = (tickets: TicketLine[], changes: Partial<EventCard> = {}): EventCard => ({
  publicAddress: "abc",
  eventTitle: "열두 번째 달",
  venueName: "새벽 소극장",
  sessions: [session],
  validTicketCount: 1,
  bookings: [{ bookingId: 31, bookingNumber: "...0091", bookedAt: "2026-03-01T10:00:00+09:00", tickets, netPaidAmount: 40000 }],
  ...changes,
});
const qr = (ticketId: number, place: string): QrTicket => ({
  ticketId,
  qrKey: `key-${ticketId}`,
  face: { place, zoneName: "R석", eventTitle: "열두 번째 달", venueName: "새벽 소극장", sessions: [session] },
});

beforeEach(() => vi.resetAllMocks());

describe("내 티켓", () => {
  it("유효한 티켓에는 QR과 공유가 있고, 취소된 티켓은 까닭만 남는다", async () => {
    vi.mocked(getBookingHistory).mockResolvedValue({
      upcoming: [card([line(), line({ ticketId: 78, label: "R석 4열 6번", number: "0091-2", status: "CANCELLED", statusLabel: "취소됨 · 관객 취소", showsQr: false })])],
      past: [],
    });
    renderWithQuery(<MyTicketsScreen tab="upcoming" />);

    const [valid, cancelled] = await screen.findAllByRole("listitem");
    expect(within(valid).getByRole("link", { name: "R석 4열 5번 QR 보기" })).toHaveAttribute("href", "/tickets/77");
    expect(within(cancelled).getByText("취소됨 · 관객 취소")).toBeVisible();
    expect(within(cancelled).queryByRole("button")).toBeNull();
    expect(screen.getByText("총 1장")).toBeVisible();
    expect(screen.getByRole("link", { name: "결제·환불 내역" })).toHaveAttribute("href", "/bookings/31/payments");
  });

  it("입장한 티켓에는 입장 완료가 붙고 QR은 그대로 있다", async () => {
    vi.mocked(getBookingHistory).mockResolvedValue({
      upcoming: [card([line({ status: "ENTERED", statusLabel: "입장 완료", sessions: [{ ...session, entered: true }] })])],
      past: [],
    });
    renderWithQuery(<MyTicketsScreen tab="upcoming" />);

    expect(await screen.findByText("입장 완료")).toBeVisible();
    expect(screen.getByRole("link", { name: "R석 4열 5번 QR 보기" })).toBeVisible();
  });

  it("묶음권에서 포기하거나 취소된 날을 적는다", async () => {
    const days = [
      { date: "2026-05-03", forfeited: false, cancelled: false, entered: false },
      { date: "2026-05-04", forfeited: true, cancelled: false, entered: false },
      { date: "2026-05-05", forfeited: false, cancelled: true, entered: false },
    ];
    vi.mocked(getBookingHistory).mockResolvedValue({ upcoming: [card([line({ label: "스탠딩A · 0091-1", sessions: days })], { sessions: days })], past: [] });
    renderWithQuery(<MyTicketsScreen tab="upcoming" />);

    expect(await screen.findByText("5/4 포기")).toBeVisible();
    expect(screen.getByText("5/5 취소됨")).toBeVisible();
    expect(screen.getByText("5/3 (일) – 5/5 (화) · 새벽 소극장")).toBeVisible();
    expect(screen.queryByText("0091-1")).toBeNull();
  });

  it("예매 건이 하나면 변경과 취소를 나란히 두고, 지난 예매에는 두지 않는다", async () => {
    vi.mocked(getBookingHistory).mockResolvedValue({ upcoming: [card([line()])], past: [card([line()])] });
    renderWithQuery(<MyTicketsScreen tab="upcoming" />);

    expect(await screen.findByRole("link", { name: "좌석·회차 변경" })).toHaveAttribute("href", "/bookings/31/change");
    expect(screen.getByRole("link", { name: "취소" })).toHaveAttribute("href", "/tickets/events/abc/cancel");
    expect(screen.getByRole("link", { name: "QR 재발행 신청" })).toHaveAttribute("href", "/bookings/31/reissue");

    cleanup();
    renderWithQuery(<MyTicketsScreen tab="past" />);
    expect(await screen.findByRole("link", { name: "결제·환불 내역" })).toBeVisible();
    expect(screen.queryByRole("link", { name: "취소" })).toBeNull();
  });

  it("묶음권은 변경 대신 출연자가 바뀐 날의 포기를 두고, 포기한 날의 금액을 적는다", async () => {
    const days = [
      { date: "2026-08-28", forfeited: true, cancelled: false, entered: false },
      { date: "2026-08-29", forfeited: false, cancelled: false, entered: false },
    ];
    const bundle = line({ sessions: days, forfeitedDays: [{ date: "2026-08-28", refundAmount: 29833, compensation: 2983 }], forfeitableDates: ["2026-08-29"] });
    const booking = { ...card([bundle]).bookings[0], bundleName: "3일권" };
    vi.mocked(getBookingHistory).mockResolvedValue({ upcoming: [card([bundle], { bookings: [booking] })], past: [] });
    renderWithQuery(<MyTicketsScreen tab="upcoming" />);

    expect(await screen.findByText("8/28 포기 · 29,833원 환불 + 배상 2,983원")).toBeVisible();
    expect(screen.getByRole("link", { name: "그날만 포기하고 환불받기" })).toHaveAttribute("href", "/tickets/77/forfeit");
    expect(screen.queryByRole("link", { name: "좌석·회차 변경" })).toBeNull();
  });

  it("공유하기 전에 양도 고지를 보이고 그 표의 링크를 복사한다", async () => {
    vi.mocked(getBookingHistory).mockResolvedValue({ upcoming: [card([line()])], past: [] });
    vi.mocked(getTicketQr).mockResolvedValue({ bookingId: 31, tickets: [qr(76, "4열 4번"), qr(77, "4열 5번")], transferNotice: "먼저 스캔한 사람이 입장합니다." });
    const user = userEvent.setup();
    renderWithQuery(<MyTicketsScreen tab="upcoming" />);

    await user.click(await screen.findByRole("button", { name: "R석 4열 5번 공유" }));
    expect(await screen.findByText("먼저 스캔한 사람이 입장합니다.")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "링크 복사", hidden: true }));

    expect(await navigator.clipboard.readText()).toBe(`${window.location.origin}/t/key-77`);
  });

  it("예매가 없으면 공연을 찾아보게 한다", async () => {
    vi.mocked(getBookingHistory).mockResolvedValue({ upcoming: [], past: [] });
    renderWithQuery(<MyTicketsScreen tab="upcoming" />);

    expect(await screen.findByText("다가오는 예매가 없습니다")).toBeVisible();
    expect(screen.getByRole("link", { name: "공연 둘러보기" })).toHaveAttribute("href", "/");
  });
});

describe("티켓", () => {
  it("연 티켓부터 보이고 몇 번째인지 알린다", async () => {
    vi.mocked(getTicketQr).mockResolvedValue({ bookingId: 31, tickets: [qr(76, "4열 4번"), qr(77, "4열 5번")], transferNotice: "고지" });
    renderWithQuery(<TicketScreen ticketId={77} />);

    expect(await screen.findByText("2장 중 2번째")).toBeVisible();
    expect(screen.getByRole("img", { name: "R석 4열 5번 입장 QR" })).toBeVisible();
    expect(screen.getByRole("button", { name: "다음 티켓" })).toBeDisabled();
  });
});
