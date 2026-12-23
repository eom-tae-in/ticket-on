/** 40,000 */
export function formatNumber(value: number): string {
  return value.toLocaleString("ko-KR");
}

/** 40,000원 */
export function formatWon(amount: number): string {
  return `${formatNumber(amount)}원`;
}
