import { useState } from "react";
import type { components } from "@/shared/api/schema";
import { returnAmountOf } from "./RefundSummary";

export type CancellationChoice = components["schemas"]["CancellationChoiceResponse"];

/** 취소할 표를 고르고, 고른 만큼 돌려줄 돈을 센다 */
export function useCancellationChoices(choices: readonly CancellationChoice[]) {
  /** 고른 것마다 취소할 장수 */
  const [counts, setCounts] = useState<Readonly<Record<number, number>>>({});
  // 새로 불러온 사이 취소할 수 있는 티켓이 줄었을 수 있다
  const countOf = ({ ticketId, tickets }: CancellationChoice) => Math.min(counts[ticketId] ?? 0, tickets.length);
  // 서버가 비싼 것부터 주므로 앞에서부터 센다
  const chosenIn = (some: readonly CancellationChoice[]) => some.flatMap((choice) => choice.tickets.slice(0, countOf(choice)));
  const chosen = chosenIn(choices);

  return {
    countOf,
    setCount: ({ ticketId }: CancellationChoice, count: number) => setCounts((current) => ({ ...current, [ticketId]: count })),
    chosenIn,
    /** 고른 표 하나하나의 환불 계산 */
    chosen,
    returnAmount: returnAmountOf(chosen),
    /** 서버에 보낼 모양 */
    requested: choices.filter((choice) => countOf(choice) > 0).map((choice) => ({ ticketId: choice.ticketId, count: countOf(choice) })),
  };
}
