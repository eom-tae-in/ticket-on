/** 내 티켓의 주소 */
export const MY_TICKETS_HREF = "/tickets";

/** 예매 완료의 주소 */
export function bookingCompleteHref(bookingId: number): string {
  return `/bookings/${bookingId}/complete`;
}

/** 결제 · 환불 내역의 주소 */
export function bookingPaymentsHref(bookingId: number): string {
  return `/bookings/${bookingId}/payments`;
}

/** 티켓 한 장의 주소 */
export function ticketHref(ticketId: number): string {
  return `${MY_TICKETS_HREF}/${ticketId}`;
}

/** 공유 링크의 주소. 뒤는 티켓의 QR 열쇠다 */
export function sharedTicketHref(qrKey: string): string {
  return `/t/${qrKey}`;
}
