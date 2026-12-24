package com.ticketon.api.notification;

import com.ticketon.application.account.port.in.UnsubscribeMarketingUseCase;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 메일의 수신 거부 링크. 로그인하지 않고 한 번에 끝난다. */
@RestController
@RequestMapping("/api/public/marketing-unsubscriptions/{key}")
@Tag(name = "마케팅 수신 거부", description = "로그인 없이 한 번에 철회한다 (docs/12 \"마케팅 발송\")")
public class UnsubscribeMarketingController {

    private final UnsubscribeMarketingUseCase unsubscribeMarketingUseCase;

    public UnsubscribeMarketingController(UnsubscribeMarketingUseCase unsubscribeMarketingUseCase) {
        this.unsubscribeMarketingUseCase = unsubscribeMarketingUseCase;
    }

    @Operation(summary = "마케팅 수신 거부", description = "철회하고 처리 결과를 메일로 알린다. 다시 열어도 처음 처리한 날을 돌려준다. 쓸 수 없는 링크면 404 "
            + "UNSUBSCRIBE_LINK_INVALID.")
    @PostMapping
    public UnsubscribeMarketingResponse unsubscribe(@PathVariable String key) {
        return new UnsubscribeMarketingResponse(KoreanTime.toDate(unsubscribeMarketingUseCase.unsubscribe(key)));
    }
}
