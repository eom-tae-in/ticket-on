import { ANONYMOUS, loadTossPayments } from "@tosspayments/tosspayments-sdk";
import { ApiError } from "@/shared/api/ApiError";
import type { PaymentRequest } from "./paymentApi";
import { paymentReturnUrls } from "./paymentReturn";
import type { TossConfig } from "./tossConfig";

/** 결제창을 닫았거나 결제창이 거절했다. message는 토스가 준 문구다 */
export class PaymentWindowError extends Error {
  constructor(
    readonly code: string,
    message: string,
  ) {
    super(message);
    this.name = "PaymentWindowError";
  }
}

/** 결제창을 띄울 준비. 예매 건을 만들기 전에 불러 두어, 결제창을 열 수 없는데 자리만 결제 중으로 묶이지 않게 한다 */
export async function preparePaymentWindow({ clientKey, sdkUrl }: TossConfig) {
  const toss = await loadTossPayments(clientKey, sdkUrl ? { src: sdkUrl } : undefined).catch(() => {
    throw ApiError.connectionFailed();
  });

  /** 결제창을 연다. 결제하면 화면이 paymentUrl로 옮겨 가므로 돌아오지 않는다 */
  return async function open({ bookingNumber, orderName, amount }: PaymentRequest, paymentUrl: string): Promise<void> {
    try {
      await toss.payment({ customerKey: ANONYMOUS }).requestPayment({
        method: "CARD",
        amount: { value: amount, currency: "KRW" },
        orderId: bookingNumber,
        orderName,
        ...paymentReturnUrls(paymentUrl, bookingNumber),
      });
    } catch (error) {
      throw new PaymentWindowError(String((error as { code?: unknown }).code ?? "UNKNOWN"), (error as Error).message);
    }
  };
}
