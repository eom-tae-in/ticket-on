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

/** 예매 취소의 주소. 여러 예매 건을 함께 취소할 수 있어 행사에 둔다 */
export function cancellationHref(publicAddress: string): string {
  return `${MY_TICKETS_HREF}/events/${publicAddress}/cancel`;
}

/** 좌석 · 회차 변경의 주소 */
export function bookingChangeHref(bookingId: number): string {
  return `/bookings/${bookingId}/change`;
}

/** QR 재발행 신청의 주소 */
export function qrReissueHref(bookingId: number): string {
  return `/bookings/${bookingId}/reissue`;
}

/** 묶음권에서 출연자가 바뀐 날을 포기하는 화면의 주소 */
export function dayForfeitHref(ticketId: number): string {
  return `${ticketHref(ticketId)}/forfeit`;
}
