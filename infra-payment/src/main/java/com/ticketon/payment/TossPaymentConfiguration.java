package com.ticketon.payment;

import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 토스페이먼츠 연결 설정 — 실행 모듈의 설정에서 읽는다. 시크릿 키는 환경 변수로만 받고 레포에 두지 않는다.
 * <ul>
 *   <li>{@code ticketon.payment.toss.secret-key} — 시크릿 키(환경 변수 TOSS_SECRET_KEY). 비어 있어도 서버는 뜨지만 토스가 모든 요청을
 *       거절해 결제가 실패한다.</li>
 *   <li>{@code ticketon.payment.toss.api-base-url} — 토스 API 주소(환경 변수 TOSS_API_BASE_URL). 키 없이 개발할 때는 가짜 결제 서버의
 *       주소를 넣는다.</li>
 *   <li>{@code ticketon.payment.toss.connect-timeout}, {@code read-timeout} — 연결 · 응답을 기다리는 시간. 넘으면 '응답 없음'이다.</li>
 * </ul>
 */
@Configuration(proxyBeanMethods = false)
public class TossPaymentConfiguration {

    @Bean
    public PaymentGatewayPort tossPaymentGateway(@Value("${ticketon.payment.toss.api-base-url}") String apiBaseUrl,
            @Value("${ticketon.payment.toss.secret-key}") String secretKey,
            @Value("${ticketon.payment.toss.connect-timeout}") Duration connectTimeout,
            @Value("${ticketon.payment.toss.read-timeout}") Duration readTimeout) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(connectTimeout).build());
        requestFactory.setReadTimeout(readTimeout);
        return new TossPaymentGatewayAdapter(clientBuilder(apiBaseUrl, secretKey).requestFactory(requestFactory).build());
    }

    /** 토스 인증 방식 — 시크릿 키를 사용자 이름으로, 비밀번호는 비운 Basic 인증. */
    static RestClient.Builder clientBuilder(String apiBaseUrl, String secretKey) {
        return RestClient.builder()
                .baseUrl(apiBaseUrl)
                .defaultHeaders(headers -> headers.setBasicAuth(secretKey, "", StandardCharsets.UTF_8));
    }
}
