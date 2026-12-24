import { groupBy } from "@/shared/lib/groupBy";
import type { PaymentForm } from "./paymentApi";

export type PricedGroup = { key: string; label: string; amount: number };

/** 구역과 조기예매 여부가 같은 티켓을 한 줄로 묶는다. 쿠폰은 따로 한 줄로 빼므로 여기서는 정가로 센다 */
export function pricedGroupsOf(tickets: PaymentForm["tickets"]): PricedGroup[] {
  const groups = groupBy(tickets, ({ zoneName, discountKind }) => `${zoneName}${discountKind === "EARLY_BIRD" ? " (조기예매)" : ""}`);
  return groups.map(([name, grouped]) => ({
    key: name,
    label: name.replace(/( \(조기예매\))?$/, (suffix) => ` × ${grouped.length}${suffix}`),
    amount: grouped.reduce((sum, { discountKind, price, regularPrice }) => sum + (discountKind === "EARLY_BIRD" ? price : regularPrice), 0),
  }));
}
