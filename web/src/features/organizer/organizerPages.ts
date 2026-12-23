export const ORGANIZER_HOME_PAGE = "/organizer";
export const NEW_APPLICATION_PAGE = "/organizer/applications/new";

export function eventsPage(organizerId: number | string): string {
  return `/organizer/${organizerId}/events`;
}
