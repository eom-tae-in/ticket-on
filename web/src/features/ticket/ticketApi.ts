import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { EntrySession } from "@/shared/ticket/ticketSessions";

export type BookingHistory = components["schemas"]["BookingHistoryResponse"];
export type EventCard = components["schemas"]["EventCardResponse"];
export type BookingLine = components["schemas"]["BookingLineResponse"];
export type TicketLine = components["schemas"]["TicketLineResponse"];
export type TicketQr = components["schemas"]["TicketQrResponse"];
export type QrTicket = components["schemas"]["QrResponse"];
/** 티켓에 적는 것 — 자리와 행사, 회차 */
export type TicketFace = Omit<components["schemas"]["TicketFaceResponse"], "sessions"> & { sessions: readonly EntrySession[] };
export type PaymentHistory = components["schemas"]["PaymentHistoryResponse"];
export type CancellationForm = components["schemas"]["CancellationFormResponse"];
export type CancellationChoice = components["schemas"]["CancellationChoiceResponse"];
export type QrReissueForm = components["schemas"]["QrReissueFormResponse"];
export type QrReissueRequest = components["schemas"]["RequestQrReissueRequest"];
export type DayForfeitForm = components["schemas"]["BundleDayForfeitFormResponse"];
export type ForfeitableDay = components["schemas"]["ForfeitableDayResponse"];

/** 내 티켓이 달라지면 버리는 값 */
export const BOOKING_HISTORY_KEY = ["booking-history"];

export function getBookingHistory(): Promise<BookingHistory> {
  return call(api.GET("/api/audience/bookings"));
}

/** 티켓의 QR. 같은 예매 건에서 QR을 보일 수 있는 티켓이 함께 온다 */
export function getTicketQr(ticketId: number): Promise<TicketQr> {
  return call(api.GET("/api/audience/tickets/{ticketId}", { params: { path: { ticketId } } }));
}

export function getPaymentHistory(bookingId: number): Promise<PaymentHistory> {
  return call(api.GET("/api/audience/bookings/{bookingId}/payment-history", { params: { path: { bookingId } } }));
}

/** 그 행사에서 취소할 수 있는 티켓과 지금 취소하면 돌려받을 돈 */
export function getCancellationForm(publicAddress: string): Promise<CancellationForm> {
  return call(api.GET("/api/audience/events/{publicAddress}/cancellation", { params: { path: { publicAddress } } }));
}

/** @param expectedReturnAmount 화면에 보인 환불 예정 금액. 그사이 금액이 바뀌었으면 취소하지 않는다 */
export async function cancelTickets(
  publicAddress: string,
  choices: { ticketId: number; count: number }[],
  expectedReturnAmount: number,
): Promise<void> {
  await call(
    api.POST("/api/audience/events/{publicAddress}/cancellation", {
      params: { path: { publicAddress } },
      body: { choices, expectedReturnAmount },
    }),
  );
}

export function getQrReissueForm(bookingId: number): Promise<QrReissueForm> {
  return call(api.GET("/api/audience/bookings/{bookingId}/qr-reissue", { params: { path: { bookingId } } }));
}

export async function requestQrReissue(bookingId: number, request: QrReissueRequest): Promise<void> {
  await call(api.POST("/api/audience/bookings/{bookingId}/qr-reissue", { params: { path: { bookingId } }, body: request }));
}

export function getDayForfeitForm(ticketId: number): Promise<DayForfeitForm> {
  return call(api.GET("/api/audience/tickets/{ticketId}/day-forfeit", { params: { path: { ticketId } } }));
}

export async function forfeitDay(ticketId: number, sessionId: number): Promise<void> {
  await call(api.POST("/api/audience/tickets/{ticketId}/day-forfeit", { params: { path: { ticketId } }, body: { sessionId } }));
}
