import type { components } from "@/shared/api/schema";

export type ReportReason = components["schemas"]["ReportEventRequest"]["reason"];

/** 신고 사유 — 신고하는 화면과 관리자 화면이 같은 이름을 쓴다 */
export const REPORT_REASONS: Record<ReportReason, string> = {
  FALSE_INFORMATION: "허위 정보",
  INAPPROPRIATE_CONTENT: "부적절한 내용",
  SUSPECTED_FRAUD: "사기 의심",
  PERFORMANCE_DELAY: "공연 지연",
  PERFORMER_CHANGE: "출연자 변경",
};
