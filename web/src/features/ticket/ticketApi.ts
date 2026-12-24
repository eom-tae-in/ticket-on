import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { TicketSession } from "@/shared/ticket/ticketSessions";

export type BookingHistory = components["schemas"]["BookingHistoryResponse"];
export type EventCard = components["schemas"]["EventCardResponse"];
export type BookingLine = components["schemas"]["BookingLineResponse"];
export type TicketLine = components["schemas"]["TicketLineResponse"];
export type TicketQr = components["schemas"]["TicketQrResponse"];
export type QrTicket = components["schemas"]["QrResponse"];
/** 티켓에 적는 것 — 자리와 행사, 회차 */
export type TicketFace = Omit<components["schemas"]["TicketFaceResponse"], "sessions"> & { sessions: readonly TicketSession[] };
export type PaymentHistory = components["schemas"]["PaymentHistoryResponse"];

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
