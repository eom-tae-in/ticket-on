/** 40,000 */
export function formatNumber(value: number): string {
  return value.toLocaleString("ko-KR");
}

/** 40,000원 */
export function formatWon(amount: number): string {
  return `${formatNumber(amount)}원`;
}

/** 44,000원 ~ 66,000원. 같으면 하나만 */
export function formatWonRange(lowest: number, highest: number): string {
  return lowest === highest ? formatWon(lowest) : `${formatWon(lowest)} ~ ${formatWon(highest)}`;
}
