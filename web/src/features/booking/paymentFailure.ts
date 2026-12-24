const KEY = "payment-failure";

/** 결제에 실패한 까닭을 결제 화면으로 넘긴다. 주소에 적으면 아무 글이나 띄우는 링크를 만들 수 있어 이 창에만 둔다 */
export function keepPaymentFailure(message: string): void {
  sessionStorage.setItem(KEY, message);
}

export function keptPaymentFailure(): string | undefined {
  return sessionStorage.getItem(KEY) ?? undefined;
}

export function forgetPaymentFailure(): void {
  sessionStorage.removeItem(KEY);
}
