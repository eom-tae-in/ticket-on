package com.ticketon.application.payment.port.out;

import java.util.Objects;

/** 승인 · 취소를 요청한 결과 셋 — 성공, 실패, 응답 없음. */
public sealed interface PaymentGatewayResult {

    /** 업체가 처리했다. */
    record Success(GatewayPayment payment) implements PaymentGatewayResult {

        public Success {
            Objects.requireNonNull(payment, "payment");
        }
    }

    /**
     * 업체가 거절했다. 돈은 움직이지 않았다.
     *
     * @param code    업체의 사유 코드
     * @param message 업체의 사유 문구 — 관객에게 그대로 보일 수 있는 한국어다
     */
    record Failure(String code, String message) implements PaymentGatewayResult {

        public Failure {
            Objects.requireNonNull(code, "code");
            Objects.requireNonNull(message, "message");
        }
    }

    /**
     * 처리됐는지 알 수 없다 — 시간 초과, 연결 끊김, 업체 서버 오류. 조회로 맞춰 보기 전에는 성공으로도 실패로도 다루지 않는다.
     *
     * @param detail 로그에 남길 사정
     */
    record NoResponse(String detail) implements PaymentGatewayResult {

        public NoResponse {
            Objects.requireNonNull(detail, "detail");
        }
    }
}
