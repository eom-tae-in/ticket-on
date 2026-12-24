import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { OAuthProvider } from "./accountApi";

export type MyAccount = components["schemas"]["MyAudienceAccountResponse"];
export type UpcomingCard = components["schemas"]["EventCardResponse"];

export const MY_ACCOUNT_KEY = ["my-account"];

export function getMyAccount(): Promise<MyAccount> {
  return call(api.GET("/api/audience/account"));
}

export async function changePhoneNumber(phoneNumber: string): Promise<void> {
  await call(api.PUT("/api/audience/account/phone-number", { body: { phoneNumber } }));
}

/** 연결을 시작한다. 브라우저를 옮길 주소를 돌려준다 */
export async function startOAuthLink(provider: OAuthProvider, returnPath: string): Promise<string> {
  return (await call(api.POST("/api/audience/account/oauth-links/{provider}", { params: { path: { provider } }, body: { returnPath } })))
    .authorizationPath;
}

export async function unlinkOAuth(provider: OAuthProvider): Promise<void> {
  await call(api.DELETE("/api/audience/account/oauth-links/{provider}", { params: { path: { provider } } }));
}

export async function logOut(): Promise<void> {
  await call(api.POST("/api/auth/audience/logout"));
}

/** 탈퇴를 막는 공연 전 티켓의 수와 그 예매 */
export async function getWithdrawalCheck(): Promise<{ ticketCount: number; cards: UpcomingCard[] }> {
  const { upcomingTicketCount } = await call(api.GET("/api/audience/account/withdrawal"));
  if (upcomingTicketCount === 0) {
    return { ticketCount: 0, cards: [] };
  }
  const { upcoming } = await call(api.GET("/api/audience/bookings"));
  return { ticketCount: upcomingTicketCount, cards: upcoming.filter((card) => card.validTicketCount > 0) };
}

export async function withdraw(): Promise<void> {
  await call(api.POST("/api/audience/account/withdrawal"));
}
