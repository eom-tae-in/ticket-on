/**
 * 로그인 영역 — 영역마다 로그인 쿠키와 CSRF 토큰이 따로다(docs/16 "서버와 연결").
 * 이름은 서버의 인증 주소(/api/auth/<영역>)와 같다. staff는 주최자 쪽 로그인이다.
 */
export type LoginArea = "audience" | "staff" | "admin" | "checkin";

const API_PATHS: Record<LoginArea, string[]> = {
  audience: ["/api/auth/audience", "/api/audience"],
  staff: ["/api/auth/staff", "/api/organizer"],
  admin: ["/api/auth/admin", "/api/admin"],
  checkin: ["/api/auth/checkin", "/api/checkin"],
};

const LOGIN_PAGES: Record<LoginArea, string> = {
  audience: "/login",
  staff: "/organizer/login",
  admin: "/admin/login",
  checkin: "/checkin/login",
};

/** API 주소가 속한 영역. 공개 경로(/api/public)처럼 영역이 없으면 관객이다. 서버의 LoginArea와 같은 규칙이다 */
export function areaOfApiPath(path: string): LoginArea {
  const areas = Object.keys(API_PATHS) as LoginArea[];
  return areas.find((area) => API_PATHS[area].some((prefix) => path === prefix || path.startsWith(`${prefix}/`))) ?? "audience";
}

/** 그 영역의 로그인 화면 주소. 로그인하면 returnPath로 돌아온다 */
export function loginPageOf(area: LoginArea, returnPath?: string): string {
  return returnPath ? `${LOGIN_PAGES[area]}?returnPath=${encodeURIComponent(returnPath)}` : LOGIN_PAGES[area];
}
