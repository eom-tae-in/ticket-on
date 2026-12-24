package com.ticketon.payment;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** 토스페이먼츠 오류 응답 — 사유 코드와 한국어 문구. */
@JsonIgnoreProperties(ignoreUnknown = true)
record TossError(String code, String message) {
}
