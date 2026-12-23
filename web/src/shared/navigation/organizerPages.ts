/** 그 주최자의 내 행사 — 주최자를 고르면 처음 여는 화면 */
export function eventsPage(organizerId: number | string): string {
  return `/organizer/${organizerId}/events`;
}
