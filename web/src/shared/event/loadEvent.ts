import { cache } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import { serverApi } from "@/shared/api/serverApi";

export type PublicEvent = components["schemas"]["PublicEventResponse"];

/** 열린 행사거나, 열 수 없는 까닭. 까닭의 문구는 서버가 준 그대로 보인다 */
export type LoadedEvent = { event: PublicEvent; refusal?: undefined } | { event?: undefined; refusal: { code: string; message: string } };

/**
 * 행사 상세를 서버에서 부른다. 링크 미리보기와 화면이 같은 값을 쓰므로 한 요청 안에서는 한 번만 부른다.
 *
 * @param previewToken 주최자가 만든 미리보기 링크의 열쇠
 */
export const loadEvent = cache(async (publicAddress: string, previewToken?: string): Promise<LoadedEvent> => {
  const api = await serverApi();
  try {
    const event = await call(
      api.GET("/api/public/events/{publicAddress}", { params: { path: { publicAddress }, query: { preview: previewToken } } }),
      { loginOptional: true },
    );
    return { event };
  } catch (error) {
    if (error instanceof ApiError && (error.status === 403 || error.status === 404)) {
      return { refusal: { code: error.code, message: error.message } };
    }
    throw error;
  }
});
