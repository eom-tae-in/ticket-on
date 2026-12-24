import type { components } from "@/shared/api/schema";
import { formatMonthDay } from "@/shared/lib/koreanTime";

export type TicketRefund = components["schemas"]["TicketRefundResponse"];

/** 어느 날짜로 계산한 공제인지 — "3/15 기준 6일 전 · 20%". 주최자 사정으로 공제가 없으면 "면제" */
export function deductionBasisOf({ deductionExempt, viewingDate, daysBefore, deductionRate }: TicketRefund): string {
  return deductionExempt ? "면제" : `${formatMonthDay(viewingDate)} 기준 ${daysBefore > 0 ? `${daysBefore}일 전` : "당일"} · ${deductionRate}%`;
}
