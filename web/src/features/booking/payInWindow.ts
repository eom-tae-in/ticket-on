import { settlePayment, type PaymentRequest } from "./paymentApi";
import { PaymentWindowError, preparePaymentWindow } from "./paymentWindow";
import type { TossConfig } from "./tossConfig";

/**
 * 결제를 만들고 결제창을 연다. 결제하면 화면이 returnHref로 옮겨 가므로, 돌아오는 것은 결제하지 않은 때뿐이다.
 *
 * @returns 결제하지 못한 까닭
 */
export async function payInWindow(toss: TossConfig, returnHref: string, request: () => Promise<PaymentRequest>): Promise<string | undefined> {
  const openWindow = await preparePaymentWindow(toss);
  const requested = await request();
  try {
    await openWindow(requested, new URL(returnHref, window.location.origin).toString());
    return undefined;
  } catch (error) {
    if (!(error instanceof PaymentWindowError)) {
      throw error;
    }
    const { code, message } = error;
    const { status, failureMessage } = await settlePayment({ result: "fail", bookingNumber: requested.bookingNumber, code, message });
    return status === "FAILED" ? (failureMessage ?? message) : undefined;
  }
}
