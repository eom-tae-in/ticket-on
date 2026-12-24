/** 그 주최자의 내 행사 — 주최자를 고르면 처음 여는 화면 */
export function eventsPage(organizerId: number | string): string {
  return `/organizer/${organizerId}/events`;
}

/** 그 주최자의 운영진 */
export function staffPage(organizerId: number | string): string {
  return `/organizer/${organizerId}/staff`;
}

/** 소유자와 연락이 끊겼을 때 운영자가 내는 신청 */
export function ownershipClaimPage(organizerId: number | string): string {
  return `${staffPage(organizerId)}/ownership-claim`;
}

/** 주최자 페이지에 보이는 소개 · SNS · 로고 고치기 */
export function publicProfilePage(organizerId: number | string): string {
  return `/organizer/${organizerId}/public-profile`;
}

/** 주최자명 · 사업자 정보 · 정산 계좌 · 닫기 — 소유자만 */
export function organizerSettingsPage(organizerId: number | string): string {
  return `/organizer/${organizerId}/settings`;
}

/** 내 프로필. 주최자를 고른 채 들어오면 왼쪽 메뉴를 그대로 둔다 */
export const MY_PROFILE_PAGE = "/organizer/me";

export function myProfilePage(organizerId?: number | string): string {
  return organizerId === undefined ? MY_PROFILE_PAGE : `${MY_PROFILE_PAGE}?organizer=${organizerId}`;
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

/** 그 행사의 정산 */
export function settlementPage(organizerId: number | string, eventId: number | string): string {
  return `${bookingStatusPage(organizerId, eventId)}/settlement`;
}

type EventIds = { organizerId: number; eventId: number };
type SessionIds = EventIds & { sessionId: number };

function sessionPage({ organizerId, eventId, sessionId }: SessionIds): string {
  return `${bookingStatusPage(organizerId, eventId)}/sessions/${sessionId}`;
}

/** 연기 신청 */
export function postponePage(session: SessionIds): string {
  return `${sessionPage(session)}/postpone`;
}

/** 회차 취소 */
export function cancelSessionPage(session: SessionIds): string {
  return `${sessionPage(session)}/cancel`;
}

/** 출연자 변경 알림 */
export function performerChangePage(session: SessionIds): string {
  return `${sessionPage(session)}/performer-change`;
}

/** 공연 지연 처리 */
export function delayPage(session: SessionIds): string {
  return `${sessionPage(session)}/delay`;
}

/** 공연 중단 처리 */
export function interruptionPage(session: SessionIds): string {
  return `${sessionPage(session)}/interruption`;
}

/** 행사 취소 */
export function cancelEventPage({ organizerId, eventId }: EventIds): string {
  return `${bookingStatusPage(organizerId, eventId)}/cancel`;
}

/** 장소 변경 신청 */
export function venueChangePage({ organizerId, eventId }: EventIds): string {
  return `${bookingStatusPage(organizerId, eventId)}/venue-change`;
}

/** 옮겨 갈 장소의 새 배치도 그리기 */
export function newFloorPlanPage({ organizerId, eventId }: EventIds, draftEventId: number): string {
  return `${venueChangePage({ organizerId, eventId })}/seat-map/${draftEventId}`;
}
