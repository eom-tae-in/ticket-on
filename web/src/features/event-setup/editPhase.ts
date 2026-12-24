import type { EventWizard } from "./eventSetupApi";

/**
 * 행사를 얼마나 고칠 수 있는지(docs/04 "상태별로 할 수 있는 것").
 * draft 작성 중 · waiting 예매가 아직 열리지 않음 · open 예매가 열려 정해진 것만 · closed 판매가 끝나 현장 준비만 · past 전부 고정
 */
export type EditPhase = "draft" | "waiting" | "open" | "closed" | "past";

const PHASES: Record<EventWizard["status"], EditPhase> = {
  DRAFT: "draft",
  AWAITING_OPEN: "waiting",
  ON_SALE: "open",
  SALES_PAUSED: "open",
  SALES_CLOSED: "closed",
  ENDED: "past",
  SETTLED: "past",
  CANCELLED: "past",
};

export function editPhaseOf({ status }: Pick<EventWizard, "status">): EditPhase {
  return PHASES[status];
}
