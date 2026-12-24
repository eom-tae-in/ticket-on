export const ORGANIZERS = { name: "주최자", href: "/admin/organizers" };
export const EVENTS = { name: "행사", href: "/admin/events" };
export const SETTLEMENTS = { name: "정산 완료 처리", href: "/admin/settlements" };

/** 주최자 상세와 정지 */
export function organizerDossierPage(organizerId: number): string {
  return `${ORGANIZERS.href}/${organizerId}`;
}

/** 비공개 행사까지 열어 보는 행사 페이지 */
export function eventPreviewPage(publicAddress: string): string {
  return `/admin/event-pages/${publicAddress}`;
}
