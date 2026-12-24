/** 행사 상세의 주소 */
export function eventPageHref(publicAddress: string): string {
  return `/events/${publicAddress}`;
}

/** 회차 선택의 주소. 로그인하지 않았으면 로그인하고 그리로 돌아온다 */
export function eventBookingHref(publicAddress: string): string {
  return `${eventPageHref(publicAddress)}/booking`;
}

/** 행사 신고의 주소. 로그인하지 않았으면 로그인하고 그리로 돌아온다 */
export function eventReportHref(publicAddress: string): string {
  return `${eventPageHref(publicAddress)}/report`;
}
