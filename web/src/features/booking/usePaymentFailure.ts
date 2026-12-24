"use client";

import { useEffect, useState } from "react";
import { forgetPaymentFailure, keptPaymentFailure } from "./paymentFailure";

/** 결제창을 여는 화면이 보일 실패한 까닭. 결제창에서 돌아온 화면이 남긴 것부터 보인다 */
export function usePaymentFailure() {
  const state = useState(keptPaymentFailure);
  useEffect(forgetPaymentFailure, []);

  // 결제창에서 브라우저의 뒤로 가기로 돌아오면 누르던 순간의 화면이 되살아난다. 남은 시간과 버튼이 맞지 않아 새로 부른다
  useEffect(() => {
    const reload = (shown: PageTransitionEvent) => shown.persisted && window.location.reload();
    window.addEventListener("pageshow", reload);
    return () => window.removeEventListener("pageshow", reload);
  }, []);

  return state;
}
