package com.ticketon.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ticketon.application.payment.port.out.GatewayPayment;
import com.ticketon.application.payment.port.out.GatewayPaymentStatus;
import com.ticketon.application.payment.port.out.PaymentApprovalRequest;
import com.ticketon.application.payment.port.out.PaymentCancelRequest;
import com.ticketon.application.payment.port.out.PaymentGatewayResult;
import com.ticketon.application.payment.port.out.PaymentLookupResult;
import com.ticketon.domain.pricing.Money;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@DisplayName("토스페이먼츠 결제 어댑터")
class TossPaymentGatewayAdapterTest {

    private static final String BASE_URL = "https://api.tosspayments.com";
    private static final String SECRET_KEY = "test_sk_example";
    private static final String AUTHORIZATION = "Basic "
            + Base64.getEncoder().encodeToString((SECRET_KEY + ":").getBytes(StandardCharsets.UTF_8));
    private static final String CONFIRM_URL = BASE_URL + "/v1/payments/confirm";
    private static final PaymentApprovalRequest APPROVAL =
            new PaymentApprovalRequest("pay_1", "order_1", Money.of(165_000));
    private static final PaymentCancelRequest CANCEL =
            new PaymentCancelRequest("pay_1", Money.of(35_000), "관객 취소", "refund-1");

    private MockRestServiceServer toss;
    private TossPaymentGatewayAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = TossPaymentConfiguration.clientBuilder(BASE_URL, SECRET_KEY);
        toss = MockRestServiceServer.bindTo(builder).build();
        adapter = new TossPaymentGatewayAdapter(builder.build());
    }

    @AfterEach
    void everyExpectedRequestWasSent() {
        toss.verify();
    }

    private static String payment(String status, long balanceAmount) {
        return """
                {"paymentKey":"pay_1","orderId":"order_1","status":"%s","totalAmount":165000,"balanceAmount":%d,
                 "method":"카드","card":{"number":"1234"},"cancels":null}
                """.formatted(status, balanceAmount);
    }

    private static String error(String code, String message) {
        return """
                {"code":"%s","message":"%s"}
                """.formatted(code, message);
    }

    @Nested
    @DisplayName("승인")
    class Approve {

        @Test
        @DisplayName("시크릿 키로 인증해 결제 열쇠 · 주문 id · 금액을 보내고, 승인된 결제를 돌려준다")
        void approves() {
            toss.expect(requestTo(CONFIRM_URL))
                    .andExpect(method(HttpMethod.POST))
                    .andExpect(header("Authorization", AUTHORIZATION))
                    .andExpect(header("Idempotency-Key", "pay_1"))
                    .andExpect(content().json("""
                            {"paymentKey":"pay_1","orderId":"order_1","amount":165000}
                            """))
                    .andRespond(withSuccess(payment("DONE", 165_000), MediaType.APPLICATION_JSON));

            assertThat(adapter.approve(APPROVAL)).isEqualTo(new PaymentGatewayResult.Success(new GatewayPayment("pay_1",
                    "order_1", GatewayPaymentStatus.APPROVED, Money.of(165_000), Money.of(165_000))));
        }

        @Test
        @DisplayName("카드 한도 초과는 실패다 — 사유 코드와 문구를 그대로 돌려준다")
        void cardLimitExceededIsFailure() {
            toss.expect(requestTo(CONFIRM_URL)).andRespond(withStatus(HttpStatus.FORBIDDEN)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(error("EXCEED_MAX_AMOUNT", "거래금액 한도를 초과했습니다.")));

            assertThat(adapter.approve(APPROVAL))
                    .isEqualTo(new PaymentGatewayResult.Failure("EXCEED_MAX_AMOUNT", "거래금액 한도를 초과했습니다."));
        }

        @Test
        @DisplayName("시간 초과는 실패가 아니라 응답 없음이다")
        void timeoutIsNoResponse() {
            toss.expect(requestTo(CONFIRM_URL)).andRespond(withException(new HttpTimeoutException("request timed out")));

            assertThat(adapter.approve(APPROVAL)).isInstanceOf(PaymentGatewayResult.NoResponse.class);
        }

        @Test
        @DisplayName("토스 서버 오류도 승인됐는지 알 수 없으므로 응답 없음이다")
        void serverErrorIsNoResponse() {
            toss.expect(requestTo(CONFIRM_URL)).andRespond(withServerError()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(error("FAILED_INTERNAL_SYSTEM_PROCESSING", "내부 시스템 처리 작업이 실패했습니다.")));

            assertThat(adapter.approve(APPROVAL)).isInstanceOf(PaymentGatewayResult.NoResponse.class);
        }

        @ParameterizedTest
        @DisplayName("이미 처리됐거나 처리 중이라는 답은 거절이 아니라 응답 없음이다 — 조회로 맞춘다")
        @CsvSource({"400,ALREADY_PROCESSED_PAYMENT", "409,IDEMPOTENT_REQUEST_PROCESSING"})
        void alreadyProcessedIsNoResponse(int status, String code) {
            toss.expect(requestTo(CONFIRM_URL)).andRespond(withStatus(HttpStatus.valueOf(status))
                    .contentType(MediaType.APPLICATION_JSON).body(error(code, "이미 처리된 결제입니다.")));

            assertThat(adapter.approve(APPROVAL)).isInstanceOf(PaymentGatewayResult.NoResponse.class);
        }

        @ParameterizedTest
        @DisplayName("읽을 수 없는 성공 응답도 응답 없음이다")
        @ValueSource(strings = {"{}", "<html></html>", "{\"paymentKey\":\"pay_1\",\"orderId\":\"order_1\","
                + "\"status\":\"NEW_STATUS\",\"totalAmount\":1,\"balanceAmount\":1}"})
        void unreadableSuccessIsNoResponse(String body) {
            toss.expect(requestTo(CONFIRM_URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

            assertThat(adapter.approve(APPROVAL)).isInstanceOf(PaymentGatewayResult.NoResponse.class);
        }
    }

    @Nested
    @DisplayName("취소")
    class Cancel {

        @Test
        @DisplayName("일부 금액을 멱등 키와 함께 취소하고, 남은 금액을 돌려준다")
        void cancelsPartially() {
            toss.expect(requestTo(BASE_URL + "/v1/payments/pay_1/cancel"))
                    .andExpect(method(HttpMethod.POST))
                    .andExpect(header("Authorization", AUTHORIZATION))
                    .andExpect(header("Idempotency-Key", "refund-1"))
                    .andExpect(content().json("""
                            {"cancelReason":"관객 취소","cancelAmount":35000}
                            """))
                    .andRespond(withSuccess(payment("PARTIAL_CANCELED", 130_000), MediaType.APPLICATION_JSON));

            assertThat(adapter.cancel(CANCEL)).isEqualTo(new PaymentGatewayResult.Success(new GatewayPayment("pay_1",
                    "order_1", GatewayPaymentStatus.PARTIALLY_CANCELLED, Money.of(165_000), Money.of(130_000))));
        }

        @Test
        @DisplayName("취소할 수 있는 금액을 넘으면 실패다")
        void tooMuchIsFailure() {
            toss.expect(requestTo(BASE_URL + "/v1/payments/pay_1/cancel"))
                    .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
                            .body(error("NOT_CANCELABLE_AMOUNT", "취소 할 수 없는 금액 입니다.")));

            assertThat(adapter.cancel(CANCEL)).isInstanceOf(PaymentGatewayResult.Failure.class);
        }

        @Test
        @DisplayName("시간 초과는 응답 없음이다")
        void timeoutIsNoResponse() {
            toss.expect(requestTo(BASE_URL + "/v1/payments/pay_1/cancel"))
                    .andRespond(withException(new HttpTimeoutException("request timed out")));

            assertThat(adapter.cancel(CANCEL)).isInstanceOf(PaymentGatewayResult.NoResponse.class);
        }
    }

    @Nested
    @DisplayName("주문 id로 조회")
    class FindByOrderId {

        private static final String ORDER_URL = BASE_URL + "/v1/payments/orders/order_1";

        @ParameterizedTest
        @DisplayName("찾은 결제의 상태를 우리 상태로 바꿔 돌려준다")
        @CsvSource({"READY,NOT_APPROVED_YET", "IN_PROGRESS,NOT_APPROVED_YET", "DONE,APPROVED",
                "PARTIAL_CANCELED,PARTIALLY_CANCELLED", "CANCELED,CANCELLED", "ABORTED,NOT_APPROVED", "EXPIRED,NOT_APPROVED"})
        void findsPayment(String tossStatus, GatewayPaymentStatus status) {
            toss.expect(requestTo(ORDER_URL))
                    .andExpect(method(HttpMethod.GET))
                    .andExpect(header("Authorization", AUTHORIZATION))
                    .andRespond(withSuccess(payment(tossStatus, 165_000), MediaType.APPLICATION_JSON));

            assertThat(adapter.findByOrderId("order_1")).isInstanceOfSatisfying(PaymentLookupResult.Found.class,
                    found -> assertThat(found.payment().status()).isEqualTo(status));
        }

        @Test
        @DisplayName("토스에 없는 주문이면 없음이다")
        void missingPaymentIsNotFound() {
            toss.expect(requestTo(ORDER_URL)).andRespond(withStatus(HttpStatus.NOT_FOUND)
                    .contentType(MediaType.APPLICATION_JSON).body(error("NOT_FOUND_PAYMENT", "존재하지 않는 결제 정보 입니다.")));

            assertThat(adapter.findByOrderId("order_1")).isEqualTo(new PaymentLookupResult.NotFound());
        }

        @Test
        @DisplayName("키 오류나 시간 초과는 없음이 아니라 알 수 없음이다")
        void otherErrorsAreUnknown() {
            toss.expect(requestTo(ORDER_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                    .contentType(MediaType.APPLICATION_JSON).body(error("UNAUTHORIZED_KEY", "인증되지 않은 시크릿 키 혹은 클라이언트 키 입니다.")));
            toss.expect(requestTo(ORDER_URL)).andRespond(withException(new HttpTimeoutException("request timed out")));

            assertThat(adapter.findByOrderId("order_1")).isInstanceOf(PaymentLookupResult.Unknown.class);
            assertThat(adapter.findByOrderId("order_1")).isInstanceOf(PaymentLookupResult.Unknown.class);
        }
    }
}
