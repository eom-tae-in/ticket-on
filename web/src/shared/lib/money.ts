/** 40,000 */
export function formatNumber(value: number): string {
  return value.toLocaleString("ko-KR");
}

/** 40,000원 */
export function formatWon(amount: number): string {
  return `${formatNumber(amount)}원`;
}

/** 정산에서 빼는 금액 — 0원이면 부호가 없다 */
export function formatDeduction(amount: number): string {
  return amount === 0 ? formatWon(0) : `−${formatWon(amount)}`;
}

/** 마이너스가 될 수 있는 정산액 */
export function formatBalance(amount: number): string {
  return amount < 0 ? formatDeduction(-amount) : formatWon(amount);
}

/** 44,000원 ~ 66,000원. 같으면 하나만 */
export function formatWonRange(lowest: number, highest: number): string {
  return lowest === highest ? formatWon(lowest) : `${formatWon(lowest)} ~ ${formatWon(highest)}`;
}

/** 좁은 화면의 큰 금액 — 2,656만원. 만 원 아래는 버리고, 100만원보다 작으면 그대로 적는다 */
export function formatWonShort(amount: number): string {
  return Math.abs(amount) < 1_000_000 ? formatWon(amount) : `${formatNumber(Math.trunc(amount / 10_000))}만원`;
}

/** 10%, 5,000원 */
export function formatDiscount({ method, value }: { method: "RATE" | "FIXED_AMOUNT"; value: number }): string {
  return method === "RATE" ? `${value}%` : formatWon(value);
}
