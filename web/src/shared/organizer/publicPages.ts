/** 누구나 보는 주최자 페이지의 주소 */
export function organizerPageHref(organizerId: number): string {
  return `/organizers/${organizerId}`;
}

/** 누구나 보는 운영진 프로필의 주소 */
export function staffProfileHref(staffAccountId: number): string {
  return `/staff/${staffAccountId}`;
}
