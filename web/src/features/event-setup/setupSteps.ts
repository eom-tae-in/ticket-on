import type { components } from "@/shared/api/schema";

export type SetupStep = components["schemas"]["EventWizardProgressResponse"]["step"];

/** 아직 만들지 않은 행사의 주소에 행사 번호 대신 쓴다. 첫 단계를 저장하면 진짜 번호로 바뀐다 */
export const NEW_EVENT_ID = "new";

/** 행사 만들기 단계 — 화면에 놓는 순서(docs/03 "행사 만들기 위저드") */
export const SETUP_STEPS: readonly { step: SetupStep; path: string; label: string }[] = [
  { step: "BASIC_INFORMATION", path: "basic", label: "기본 정보" },
  { step: "SCHEDULE", path: "schedule", label: "회차" },
  { step: "SEATING", path: "seat-map", label: "좌석·구역" },
  { step: "PRICING", path: "pricing", label: "가격·할인" },
  { step: "BOOKING_SETTINGS", path: "sales", label: "판매 설정" },
  { step: "ENTRANCES_AND_CHECKIN_ACCOUNTS", path: "checkin", label: "입구·검표" },
  { step: "REVIEW", path: "review", label: "검토" },
];

export function stepIndexOf(step: SetupStep): number {
  return SETUP_STEPS.findIndex((candidate) => candidate.step === step);
}

export function setupPage(organizerId: number | string, eventId: number | string, step: SetupStep): string {
  return `/organizer/${organizerId}/events/${eventId}/setup/${SETUP_STEPS[stepIndexOf(step)].path}`;
}
