import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { PaymentReturn } from "./paymentReturn";

export type PaymentForm = components["schemas"]["BookingFormResponse"];
export type PaymentRequest = components["schemas"]["PaymentRequestResponse"];
export type PaymentOutcome = components["schemas"]["BookingPaymentResponse"];
export type BookingChange = components["schemas"]["BookingChangeResponse"];
export type ConsentItem = PaymentForm["consents"][number]["item"];

/** 결제 화면에 보일 금액과 예매자, 받을 확인. 쿠폰 코드를 넣으면 할인한 금액으로 온다 */
export function getPaymentForm(holdId: number, couponCode?: string): Promise<PaymentForm> {
  return call(api.GET("/api/audience/seat-holds/{holdId}/payment-form", { params: { path: { holdId }, query: { couponCode } } }));
}

/** 예매 건을 만든다. 결제창은 이 답의 금액으로 연다 */
export function requestBooking(holdId: number, agreedConsents: ConsentItem[], couponCode?: string): Promise<PaymentRequest> {
  return call(api.POST("/api/audience/seat-holds/{holdId}/bookings", { params: { path: { holdId } }, body: { couponCode, agreedConsents } }));
}

/** 새 자리를 고른 뒤 보일 변경 계산 */
export function getBookingChange(holdId: number): Promise<BookingChange> {
  return call(api.GET("/api/audience/seat-holds/{holdId}/change", { params: { path: { holdId } } }));
}

/** 변경을 확정하고 새 티켓의 결제를 만든다. 화면에 보인 금액과 달라졌으면 만들지 않는다 */
export function requestBookingChange(change: BookingChange, agreedConsents: ConsentItem[]): Promise<PaymentRequest> {
  return call(
    api.POST("/api/audience/seat-holds/{holdId}/change", {
      params: { path: { holdId: change.holdId } },
      body: { agreedConsents, expectedRefundAmount: change.refundAmount, expectedPaymentAmount: change.paymentAmount },
    }),
  );
}

/** 결제창의 결과를 서버에 알리고 결제가 어떻게 됐는지 듣는다. 여러 번 알려도 두 번 결제되지 않는다 */
export function settlePayment(returned: PaymentReturn): Promise<PaymentOutcome> {
  if (returned.result === "success") {
    const { paymentKey, bookingNumber, amount } = returned;
    return call(api.POST("/api/audience/bookings/payment-approval", { body: { paymentKey, bookingNumber, amount } }));
  }
  const { bookingNumber, code, message } = returned;
  return call(api.POST("/api/audience/bookings/payment-failure", { body: { bookingNumber, code, message } }));
}

export type BookingSummary = components["schemas"]["BookingSummaryResponse"];

/** 예매 완료 화면에 보일 것 */
export function getBookingSummary(bookingId: number): Promise<BookingSummary> {
  return call(api.GET("/api/audience/bookings/{bookingId}", { params: { path: { bookingId } } }));
}
