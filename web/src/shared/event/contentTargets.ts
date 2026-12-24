import type { components } from "@/shared/api/schema";

/** 행사 페이지에서 관리자가 수정을 요청하거나 주최자가 바꾸는 곳 */
export type ContentTarget = components["schemas"]["OpenEventCorrection"]["target"];

export const CONTENT_TARGETS: Record<ContentTarget, string> = {
  TITLE: "행사 이름",
  INTRODUCTION: "소개",
  POSTER: "포스터",
  VENUE_DETAILS: "장소 상세 안내",
  MAP_LINK: "지도 링크",
  PUBLIC_CONTACT: "문의처",
  SESSION_PERFORMERS: "회차의 출연",
};
