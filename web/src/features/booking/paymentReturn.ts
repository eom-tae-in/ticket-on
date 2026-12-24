import { eventBookingHref } from "@/shared/event/eventPages";
import { singleValue } from "@/shared/navigation/searchParams";

/** 결제창에서 돌아온 결과 — 토스가 주소 뒤에 붙여 준 값 */
export type PaymentReturn =
  | { result: "success"; bookingNumber: string; paymentKey: string; amount: number }
  | { result: "fail"; bookingNumber: string; code: string; message: string };

/**
 * 결제창이 돌려보낼 주소. 회차가 적힌 결제 화면 주소에 결과를 덧붙인다.
 * 창을 닫으면 토스가 주문 번호를 주지 않으므로 실패 주소에는 예매번호를 미리 적어 둔다.
 */
export function paymentReturnUrls(paymentUrl: string, bookingNumber: string): { successUrl: string; failUrl: string } {
  const withParams = (params: Record<string, string>) => {
    const url = new URL(paymentUrl);
    for (const [name, value] of Object.entries(params)) {
      url.searchParams.set(name, value);
    }
    return url.toString();
  };
  return { successUrl: withParams({ result: "success" }), failUrl: withParams({ result: "fail", booking: bookingNumber }) };
}

/** 주소 뒤의 값에서 읽는다. 결제창에서 돌아온 것이 아니면 undefined */
export function paymentReturnOf(values: Record<string, string | string[] | undefined>): PaymentReturn | undefined {
  const value = (name: string) => singleValue(values[name]) ?? "";
  const result = value("result");
  if (result === "success" && value("orderId") && value("paymentKey")) {
    return { result, bookingNumber: value("orderId"), paymentKey: value("paymentKey"), amount: Number(value("amount")) };
  }
  if (result === "fail" && value("booking")) {
    return { result, bookingNumber: value("booking"), code: value("code"), message: value("message") };
  }
  return undefined;
}

/** 결과를 뺀 결제 화면 주소. 고른 회차만 남긴다 */
export function paymentHrefWithoutResult(publicAddress: string, values: Record<string, string | string[] | undefined>): string {
  const params = new URLSearchParams();
  for (const name of ["sessions", "bundle"]) {
    const value = singleValue(values[name]);
    if (value) {
      params.set(name, value);
    }
  }
  return `${eventBookingHref(publicAddress)}/payment?${params}`;
}
