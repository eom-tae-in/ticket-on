import type { SuspensionStage } from "./directoryApi";

/** 정지 4단계 (docs/01 "정지 4단계") — 가벼운 것부터 */
export const SUSPENSION_STAGES: readonly { stage: SuspensionStage; name: string; description: string }[] = [
  { stage: "NEW_EVENTS_BLOCKED", name: "1 신규 개설 차단", description: "새 행사·판매 시작만 막음" },
  { stage: "SALES_STOPPED", name: "2 + 판매 중단", description: "고른 행사의 판매 중단, 기존 예매 유지" },
  { stage: "FULL_REFUND", name: "3 + 전원 환불", description: "고른 행사의 남은 회차 전부 취소" },
  { stage: "PERMANENT", name: "4 영구 정지", description: "남은 행사 전부 환불, 주최자를 닫고 소유자를 차단" },
];

export function stageIndexOf(stage: SuspensionStage): number {
  return SUSPENSION_STAGES.findIndex((candidate) => candidate.stage === stage);
}
