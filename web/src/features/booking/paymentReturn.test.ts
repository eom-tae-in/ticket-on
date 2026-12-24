import { describe, expect, it } from "vitest";
import { paymentReturnOf, paymentReturnUrls } from "./paymentReturn";

const valuesOf = (url: string) => Object.fromEntries(new URL(url).searchParams);

describe("결제창에서 돌아오는 주소", () => {
  const { successUrl, failUrl } = paymentReturnUrls("http://localhost/events/abc/booking/payment?sessions=1-2&bundle=5", "202612240091");

  it("고른 회차를 지키고, 성공하면 토스가 붙인 값을 읽는다", () => {
    const values = valuesOf(`${successUrl}&paymentKey=key&orderId=202612240091&amount=80000`);

    expect(values).toMatchObject({ sessions: "1-2", bundle: "5" });
    expect(paymentReturnOf(values)).toEqual({ result: "success", bookingNumber: "202612240091", paymentKey: "key", amount: 80000 });
  });

  it("창을 닫아 주문 번호가 없어도 어느 예매 건인지 안다", () => {
    expect(paymentReturnOf(valuesOf(`${failUrl}&code=PAY_PROCESS_CANCELED&message=${encodeURIComponent("취소했습니다")}`))).toEqual({
      result: "fail",
      bookingNumber: "202612240091",
      code: "PAY_PROCESS_CANCELED",
      message: "취소했습니다",
    });
  });

  it("결제창에서 돌아온 것이 아니면 없다", () => {
    expect(paymentReturnOf({ sessions: "1" })).toBeUndefined();
    expect(paymentReturnOf({ result: "success" })).toBeUndefined();
  });
});
