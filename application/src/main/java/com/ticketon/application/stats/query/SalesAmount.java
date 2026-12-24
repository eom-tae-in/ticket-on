package com.ticketon.application.stats.query;

/** 행사의 판매액과 환불액(원). 배상액과 지연 환급액은 정산에서 따로 본다(docs/11 "판매 집계"). */
public record SalesAmount(long paid, long refunded) {

    /** 순매출 — 판매 − 환불. */
    public long net() {
        return paid - refunded;
    }
}
