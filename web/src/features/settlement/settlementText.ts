import { formatLongMonthDay, formatMonthDay } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import type { EventSettlement, SettlementDeduction } from "./settlementApi";

const CAUSES: Record<SettlementDeduction["cause"], string> = {
  PERFORMER_CHANGE: "출연자 변경 · 취소",
  SESSION_CANCELLED: "회차 취소",
  EVENT_CANCELLED: "행사 취소",
  PERFORMANCE_STOPPED: "공연 중단",
  PERFORMANCE_DELAY: "공연 지연",
};

/** 정산에서 빼는 금액 — 0원이면 부호가 없다 */
export function formatDeduction(amount: number): string {
  return amount === 0 ? formatWon(0) : `−${formatWon(amount)}`;
}

/** 마이너스가 될 수 있는 정산액 */
export function formatBalance(amount: number): string {
  return amount < 0 ? formatDeduction(-amount) : formatWon(amount);
}

/** "12/11 출연자 변경 · 취소 9장". 날짜가 여럿이면 "12/11 외 2일" */
export function describeDeduction({ cause, dates, ticketCount }: SettlementDeduction): string {
  const [first, ...rest] = dates;
  const days = rest.length > 0 ? `${formatMonthDay(first)} 외 ${rest.length}일` : formatMonthDay(first);
  return `${days} ${CAUSES[cause]} ${formatNumber(ticketCount)}장`;
}

/** 화면 맨 위의 안내 — 언제 정산되는지, 또는 언제 정산했는지 */
export function describeSchedule({ state, dueDate, completedAt, cancelled }: EventSettlement): { title: string; description: string } {
  if (state === "COMPLETED" && completedAt) {
    return { title: `${formatLongMonthDay(completedAt)}에 정산했습니다`, description: "그때 등록되어 있던 정산 계좌로 정산했습니다. 이 정산은 바뀌지 않습니다." };
  }
  const description = "환불 가능 기간이 끝난 뒤 정산됩니다. 정산 완료는 플랫폼 관리자가 처리합니다.";
  return dueDate
    ? { title: `정산 예정일: ${formatLongMonthDay(dueDate)} · 행사 ${cancelled ? "취소" : "종료"} 후 영업일 7일 이내`, description }
    : { title: "정산은 행사 종료 후 영업일 7일 이내에 합니다", description };
}
