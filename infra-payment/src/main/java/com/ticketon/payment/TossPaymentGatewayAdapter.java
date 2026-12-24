package com.ticketon.payment;

import com.ticketon.application.payment.port.out.GatewayPayment;
import com.ticketon.application.payment.port.out.PaymentApprovalRequest;
import com.ticketon.application.payment.port.out.PaymentCancelRequest;
import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import com.ticketon.application.payment.port.out.PaymentGatewayResult;
import com.ticketon.application.payment.port.out.PaymentLookupResult;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 토스페이먼츠 승인 · 취소 · 조회(docs/16 "결제"). 인증 머리글과 시간 제한은 {@link TossPaymentConfiguration}이 정한다.
 * <p>
 * <b>처리됐는지 확실하지 않으면 모두 '응답 없음'이다.</b> 시간 초과뿐 아니라 토스 서버 오류(5xx), 앞선 같은 요청이 아직 처리 중이라는 답, 이미
 * 처리된 결제라는 답, 읽을 수 없는 성공 응답이 그렇다. 실패로 다루면 돈이 빠져나간 관객의 좌석을 풀게 된다. 이때는 주문 id로 조회해 맞춘다.
 */
class TossPaymentGatewayAdapter implements PaymentGatewayPort {

    private static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final String PAYMENT_NOT_FOUND = "NOT_FOUND_PAYMENT";

    /** 거절이 아니라 "앞선 요청이 처리했거나 처리하는 중"이라는 답. */
    private static final Set<String> UNSETTLED_CODES = Set.of("ALREADY_PROCESSED_PAYMENT", "ALREADY_PROCESSING_REQUEST",
            "IDEMPOTENT_REQUEST_PROCESSING");

    private final RestClient restClient;

    TossPaymentGatewayAdapter(RestClient restClient) {
        this.restClient = Objects.requireNonNull(restClient, "restClient");
    }

    @Override
    public PaymentGatewayResult approve(PaymentApprovalRequest request) {
        Map<String, Object> body = Map.of(
                "paymentKey", request.paymentKey(),
                "orderId", request.orderId(),
                "amount", request.amount().won());
        return resultOf(send(restClient.post().uri("/v1/payments/confirm")
                .header(IDEMPOTENCY_KEY, request.paymentKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)));
    }

    @Override
    public PaymentGatewayResult cancel(PaymentCancelRequest request) {
        Map<String, Object> body = Map.of(
                "cancelReason", request.reason(),
                "cancelAmount", request.amount().won());
        return resultOf(send(restClient.post().uri("/v1/payments/{paymentKey}/cancel", request.paymentKey())
                .header(IDEMPOTENCY_KEY, request.idempotencyKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)));
    }

    @Override
    public PaymentLookupResult findByOrderId(String orderId) {
        return switch (send(restClient.get().uri("/v1/payments/orders/{orderId}", orderId))) {
            case Reply.Processed(GatewayPayment payment) -> new PaymentLookupResult.Found(payment);
            case Reply.Refused(String code, String message) -> code.equals(PAYMENT_NOT_FOUND)
                    ? new PaymentLookupResult.NotFound()
                    : new PaymentLookupResult.Unknown(code + " " + message);
            case Reply.Unclear(String detail) -> new PaymentLookupResult.Unknown(detail);
        };
    }

    private static PaymentGatewayResult resultOf(Reply reply) {
        return switch (reply) {
            case Reply.Processed(GatewayPayment payment) -> new PaymentGatewayResult.Success(payment);
            case Reply.Refused(String code, String message) -> UNSETTLED_CODES.contains(code)
                    ? new PaymentGatewayResult.NoResponse(code + " " + message)
                    : new PaymentGatewayResult.Failure(code, message);
            case Reply.Unclear(String detail) -> new PaymentGatewayResult.NoResponse(detail);
        };
    }

    private static Reply send(RestClient.RequestHeadersSpec<?> request) {
        try {
            return request.exchange((sent, response) -> {
                if (response.getStatusCode().is2xxSuccessful()) {
                    TossPayment payment = response.bodyTo(TossPayment.class);
                    return payment == null ? new Reply.Unclear("빈 응답") : new Reply.Processed(payment.toGatewayPayment());
                }
                if (response.getStatusCode().is4xxClientError()) {
                    TossError error = response.bodyTo(TossError.class);
                    return error == null || error.code() == null || error.message() == null
                            ? new Reply.Unclear("사유 없는 오류 응답 " + response.getStatusCode())
                            : new Reply.Refused(error.code(), error.message());
                }
                return new Reply.Unclear("토스 서버 응답 " + response.getStatusCode());
            });
        } catch (RestClientException | IllegalArgumentException exception) {
            return new Reply.Unclear(exception.toString());
        }
    }

    /** 토스의 답 — 처리함, 거절함, 알 수 없음. */
    private sealed interface Reply {

        record Processed(GatewayPayment payment) implements Reply {
        }

        record Refused(String code, String message) implements Reply {
        }

        record Unclear(String detail) implements Reply {
        }
    }
}
