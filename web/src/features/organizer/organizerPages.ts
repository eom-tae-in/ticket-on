export const ORGANIZER_HOME_PAGE = "/organizer";
export const NEW_APPLICATION_PAGE = "/organizer/applications/new";

/** 닫은 주최자를 다시 여는 신청서 */
export function reopeningPage(organizerId: number): string {
  return `${NEW_APPLICATION_PAGE}?reopen=${organizerId}`;
}
