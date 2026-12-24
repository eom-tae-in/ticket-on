export const ORGANIZERS = { name: "주최자", href: "/admin/organizers" };
export const EVENTS = { name: "행사", href: "/admin/events" };
export const EVENT_CATEGORIES = { name: "기타 카테고리", href: "/admin/events/categories" };
export const BOOKINGS = { name: "예매 찾기", href: "/admin/bookings" };
export const USERS = { name: "사용자 찾기", href: "/admin/users" };
export const STAFF = { name: "운영진 찾기", href: "/admin/staff" };
export const SETTLEMENTS = { name: "정산 완료 처리", href: "/admin/settlements" };
export const MARKETING = { name: "마케팅 발송", href: "/admin/marketing" };
export const BLOCKS = { name: "차단 목록", href: "/admin/blocks" };
export const ADMIN_ACCOUNTS = { name: "관리자 계정", href: "/admin/admins" };

/** 주최자 상세와 정지 */
export function organizerDossierPage(organizerId: number): string {
  return `${ORGANIZERS.href}/${organizerId}`;
}

/** 정산 완료 확인 */
export function settlementReviewPage(eventId: number): string {
  return `${SETTLEMENTS.href}/${eventId}`;
}

/** 비공개 행사까지 열어 보는 행사 페이지 */
export function eventPreviewPage(publicAddress: string): string {
  return `/admin/event-pages/${publicAddress}`;
}

/** 관리자가 직접 등록한 취소 문의 */
export function cancellationInquiryPage(inquiryId: number): string {
  return `/admin/tasks/cancellation-inquiry/${inquiryId}`;
}

/** 관리자가 직접 등록한 주최자 정보 제공 요청 */
export function informationRequestPage(requestId: number): string {
  return `/admin/tasks/organizer-information/${requestId}`;
}
