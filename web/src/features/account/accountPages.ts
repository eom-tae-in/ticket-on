import { MY_ACCOUNT_HREF } from "@/shared/navigation/myPages";
import type { EmailAccountKind, OAuthProvider } from "./accountApi";

export const LOGIN_PAGE = { audience: "/login", staff: "/organizer/login", admin: "/admin/login" } as const;
export const SIGN_UP_PAGE: Record<EmailAccountKind, string> = { audience: "/signup", staff: "/organizer/signup" };
/** 비밀번호 찾기에서 어느 계정인지 미리 고른다 */
export const FORGOT_PASSWORD_PAGE: Record<EmailAccountKind, string> = {
  audience: "/forgot-password",
  staff: "/forgot-password?account=staff",
};

export const PROVIDER_NAMES: Record<OAuthProvider, string> = { KAKAO: "카카오", GOOGLE: "구글" };

/** 마이의 계정 정보에서 연결을 시작할 때 보내는 경로. 로그인하려던 것과 가른다 */
export const OAUTH_LINK_RETURN_PATH = `${MY_ACCOUNT_HREF}?link=done`;
export const OAUTH_LINK_FAILED_PAGE = `${MY_ACCOUNT_HREF}?link=failed`;

/** 로그인하면 돌아갈 경로를 이어 붙인다 */
export function withReturnPath(page: string, returnPath: string | undefined): string {
  return returnPath ? `${page}${page.includes("?") ? "&" : "?"}returnPath=${encodeURIComponent(returnPath)}` : page;
}
