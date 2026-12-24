/** 그 주최자의 내 행사 — 주최자를 고르면 처음 여는 화면 */
export function eventsPage(organizerId: number | string): string {
  return `/organizer/${organizerId}/events`;
}

/** 그 행사의 예매 현황 — 판매를 시작한 행사의 첫 화면 */
export function bookingStatusPage(organizerId: number | string, eventId: number | string): string {
  return `${eventsPage(organizerId)}/${eventId}`;
}

/** 그 행사의 설정 */
export function eventSettingsPage(organizerId: number | string, eventId: number | string): string {
  return `${bookingStatusPage(organizerId, eventId)}/settings`;
}

/** 그 행사의 관계자석 · 초대권 */
export function invitationsPage(organizerId: number | string, eventId: number | string): string {
  return `${eventsPage(organizerId)}/${eventId}/invitations`;
}

/** 초대권 발권 */
export function issueInvitationsPage(organizerId: number | string, eventId: number | string): string {
  return `${invitationsPage(organizerId, eventId)}/new`;
}

/** 판매를 시작한 뒤 관계자석 정하기 */
export function staffSeatsPage(organizerId: number | string, eventId: number | string): string {
  return `${invitationsPage(organizerId, eventId)}/staff-seats`;
}

/** 그 행사의 입장 현황 */
export function entryStatusPage(organizerId: number | string, eventId: number | string): string {
  return `${eventsPage(organizerId)}/${eventId}/entries`;
}

/** 그 행사의 검표 계정과 입구 */
export function checkinSetupPage(organizerId: number | string, eventId: number | string): string {
  return `${eventsPage(organizerId)}/${eventId}/checkin`;
}
