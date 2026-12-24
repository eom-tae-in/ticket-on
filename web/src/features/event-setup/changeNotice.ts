import { ApiError } from "@/shared/api/ApiError";
import type { components } from "@/shared/api/schema";

type Required = components["schemas"]["ChangeNoticeRequiredResponse"];

/** 예매자에게 알릴지 고르는 창에 보일 것 */
export type ChangeNoticeQuestion = Pick<Required, "changes" | "audienceCount">;
export type ChangeNotice = "NOTIFY" | "DO_NOT_NOTIFY";

/** 서버가 알릴지 먼저 고르라고 거절했으면 그 물음 */
export function changeNoticeQuestionOf(error: unknown): ChangeNoticeQuestion | undefined {
  return error instanceof ApiError && error.code === "CHANGE_NOTICE_REQUIRED" ? (error.body as Required) : undefined;
}
