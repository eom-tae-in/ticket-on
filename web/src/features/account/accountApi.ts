import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

type Schemas = components["schemas"];

/** 이메일로 가입하는 계정 — 관객과 주최자 쪽 로그인. 이름은 서버의 인증 주소와 같다 */
export type EmailAccountKind = "audience" | "staff";
/** 이메일과 비밀번호로 로그인하는 계정. 관리자는 최고 관리자가 발급해 가입과 비밀번호 찾기가 없다 */
export type PasswordAccountKind = EmailAccountKind | "admin";

export type OAuthProvider = Schemas["OAuthProvidersResponse"]["providers"][number];
export type OAuthLoginResult = Schemas["OAuthLoginResultResponse"];

const LOGIN: Record<PasswordAccountKind, (body: Schemas["LogInAudienceRequest"]) => Promise<{ returnPath: string }>> = {
  audience: (body) => call(api.POST("/api/auth/audience/login", { body })),
  staff: (body) => call(api.POST("/api/auth/staff/login", { body })),
  admin: (body) => call(api.POST("/api/auth/admin/login", { body })),
};

/** 로그인한다. 이어서 갈 화면 경로를 돌려준다 */
export async function logIn(kind: PasswordAccountKind, body: Schemas["LogInAudienceRequest"]): Promise<string> {
  return (await LOGIN[kind](body)).returnPath;
}

export async function signUpAudience(body: Schemas["SignUpAudienceRequest"]): Promise<void> {
  await call(api.POST("/api/auth/audience/signup", { body }));
}

export async function signUpStaff(body: Schemas["SignUpStaffRequest"]): Promise<void> {
  await call(api.POST("/api/auth/staff/signup", { body }));
}

export async function getRandomNickname(): Promise<string> {
  return (await call(api.GET("/api/auth/staff/random-nickname"))).nickname;
}

/** 인증 메일을 다시 보낸다. 가입한 이메일이 아니어도 성공이다. 돌아갈 화면은 메일의 링크에 실린다 */
export async function resendVerificationMail(kind: EmailAccountKind, body: Schemas["ResendVerificationMailRequest"]): Promise<void> {
  await call(
    kind === "audience"
      ? api.POST("/api/auth/audience/email-verification-mail", { body })
      : api.POST("/api/auth/staff/email-verification-mail", { body }),
  );
}

export async function verifyEmail(kind: EmailAccountKind, token: string): Promise<void> {
  await call(
    kind === "audience"
      ? api.POST("/api/auth/audience/email-verification", { body: { token } })
      : api.POST("/api/auth/staff/email-verification", { body: { token } }),
  );
}

/** 비밀번호 재설정 메일을 보낸다. 가입한 이메일이 아니어도 성공이다. 돌아갈 화면은 메일의 링크에 실린다 */
export async function requestPasswordReset(kind: EmailAccountKind, body: Schemas["RequestPasswordResetRequest"]): Promise<void> {
  await call(
    kind === "audience"
      ? api.POST("/api/auth/audience/password-reset-request", { body })
      : api.POST("/api/auth/staff/password-reset-request", { body }),
  );
}

export async function resetPassword(kind: EmailAccountKind, body: Schemas["ResetPasswordRequest"]): Promise<void> {
  await call(
    kind === "audience" ? api.POST("/api/auth/audience/password-reset", { body }) : api.POST("/api/auth/staff/password-reset", { body }),
  );
}

/** 지금 쓸 수 있는 카카오·구글. 서버에 키가 없으면 빠진다 */
export async function getOAuthProviders(): Promise<OAuthProvider[]> {
  return (await call(api.GET("/api/auth/audience/oauth2/providers"))).providers;
}

export function getOAuthResult(): Promise<OAuthLoginResult> {
  return call(api.GET("/api/auth/audience/oauth2/result"));
}

export function signUpWithOAuth(body: Schemas["OAuthSignUpRequest"]): Promise<Schemas["OAuthSignUpResponse"]> {
  return call(api.POST("/api/auth/audience/oauth2/signup", { body }));
}

/** 카카오·구글 로그인을 시작하는 주소. 끝나면 /oauth/result로 돌아온다 */
export function oauthStartPath(provider: OAuthProvider, returnPath?: string): string {
  const query = returnPath ? `?returnPath=${encodeURIComponent(returnPath)}` : "";
  return `/api/auth/audience/oauth2/authorization/${provider.toLowerCase()}${query}`;
}

/**
 * 광고 메일의 링크로 마케팅 수신을 끊는다. 로그인하지 않아도 된다.
 *
 * @returns 끊은 날. 이미 끊었으면 그때의 날
 */
export async function unsubscribeMarketing(key: string): Promise<string> {
  const { withdrawnOn } = await call(api.POST("/api/public/marketing-unsubscriptions/{key}", { params: { path: { key } } }), {
    loginOptional: true,
  });
  return withdrawnOn;
}
