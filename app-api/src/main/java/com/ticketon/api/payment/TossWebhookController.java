package com.ticketon.api.payment;

import com.ticketon.application.booking.port.in.ReconcilePaymentsUseCase;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 토스페이먼츠 웹훅 수신. <b>받은 내용은 믿지 않는다</b> — 누구나 부를 수 있는 주소라 주문 id만 꺼내 토스에 직접 묻는다. 정상으로 답하면 토스가 다시 보내지
 * 않는다. 웹훅을 놓쳐도 배치가 1분마다 맞춘다.
 */
@RestController
@Hidden
public class TossWebhookController {

    /** 토스 개발자센터에 등록하는 주소의 경로. 로그인과 CSRF 토큰 없이 받는다. */
    public static final String PATH = "/api/webhooks/toss";

    private final ReconcilePaymentsUseCase reconcilePaymentsUseCase;

    public TossWebhookController(ReconcilePaymentsUseCase reconcilePaymentsUseCase) {
        this.reconcilePaymentsUseCase = reconcilePaymentsUseCase;
    }

    @PostMapping(PATH)
    public void receive(@RequestBody TossWebhookRequest request) {
        if (request.data() != null && request.data().orderId() != null) {
            reconcilePaymentsUseCase.reconcileOne(request.data().orderId());
        }
    }
}
