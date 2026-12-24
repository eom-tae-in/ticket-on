package com.ticketon.payment;

import static org.assertj.core.api.Assertions.assertThat;

import com.ticketon.application.payment.port.out.PaymentApprovalRequest;
import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import com.ticketon.application.payment.port.out.PaymentGatewayResult;
import com.ticketon.domain.pricing.Money;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.core.env.MapPropertySource;

/** 실행 모듈은 com.ticketon 전체를 스캔해 runtimeOnly로 묶인 어댑터를 포트에 연결한다. */
@DisplayName("토스페이먼츠 어댑터의 빈 등록")
class TossPaymentRegistrationTest {

    @Test
    @DisplayName("결제 포트를 토스 어댑터가 구현하고, 설정한 시간이 지나도 답이 없으면 응답 없음이다")
    void readTimeoutComesFromConfiguration() throws IOException {
        // 연결은 받아 주지만 답은 하지 않는 서버
        try (ServerSocket silentServer = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
                var context = new AnnotationConfigApplicationContext()) {
            context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", Map.of(
                    "ticketon.payment.toss.api-base-url", "http://127.0.0.1:" + silentServer.getLocalPort(),
                    "ticketon.payment.toss.secret-key", "test_sk_example",
                    "ticketon.payment.toss.connect-timeout", "PT1S",
                    "ticketon.payment.toss.read-timeout", "PT0.2S")));
            context.getBeanFactory().setConversionService(new DefaultFormattingConversionService());
            context.scan("com.ticketon.payment");
            context.refresh();

            PaymentGatewayPort port = context.getBean(PaymentGatewayPort.class);

            assertThat(port).isInstanceOf(TossPaymentGatewayAdapter.class);
            assertThat(port.approve(new PaymentApprovalRequest("pay_1", "order_1", Money.of(1_000))))
                    .isInstanceOf(PaymentGatewayResult.NoResponse.class);
        }
    }
}
