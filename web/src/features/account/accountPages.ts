import type { EmailAccountKind, OAuthProvider } from "./accountApi";

export const LOGIN_PAGE = { audience: "/login", staff: "/organizer/login", admin: "/admin/login" } as const;
export const SIGN_UP_PAGE: Record<EmailAccountKind, string> = { audience: "/signup", staff: "/organizer/signup" };
/** 비밀번호 찾기에서 어느 계정인지 미리 고른다 */
export const FORGOT_PASSWORD_PAGE: Record<EmailAccountKind, string> = {
  audience: "/forgot-password",
  staff: "/forgot-password?account=staff",
};

export const PROVIDER_NAMES: Record<OAuthProvider, string> = { KAKAO: "카카오", GOOGLE: "구글" };

/** 로그인하면 돌아갈 경로를 이어 붙인다 */
export function withReturnPath(page: string, returnPath: string | undefined): string {
  return returnPath ? `${page}${page.includes("?") ? "&" : "?"}returnPath=${encodeURIComponent(returnPath)}` : page;
}
