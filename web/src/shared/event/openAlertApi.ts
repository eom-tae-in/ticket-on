import { ApiError } from "@/shared/api/ApiError";
import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

export type OpenAlert = components["schemas"]["OpenAlertResponse"];

const pathOf = (publicAddress: string) => ({ params: { path: { publicAddress } } });

/** 이 행사의 오픈 알림을 신청했는지. 관객으로 로그인하지 않았으면 신청하지 않은 것으로 본다 */
export async function findOpenAlert(publicAddress: string): Promise<OpenAlert> {
  try {
    return await call(api.GET("/api/audience/events/{publicAddress}/open-alert", pathOf(publicAddress)), { loginOptional: true });
  } catch (error) {
    if (error instanceof ApiError && (error.status === 401 || error.status === 403)) {
      return { requested: false, receiving: true };
    }
    throw error;
  }
}

export const requestOpenAlert = (publicAddress: string): Promise<OpenAlert> =>
  call(api.PUT("/api/audience/events/{publicAddress}/open-alert", pathOf(publicAddress)));

export async function cancelOpenAlert(publicAddress: string): Promise<void> {
  await call(api.DELETE("/api/audience/events/{publicAddress}/open-alert", pathOf(publicAddress)));
}

export type OpenAlertList = components["schemas"]["OpenAlertListResponse"];

export const OPEN_ALERTS_KEY = ["open-alerts"];

/** 오픈 알림을 신청하고 아직 열리지 않은 행사 */
export function getOpenAlerts(): Promise<OpenAlertList> {
  return call(api.GET("/api/audience/open-alerts"));
}
