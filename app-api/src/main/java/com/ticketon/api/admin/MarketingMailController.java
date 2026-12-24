package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.SendMarketingMailUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 마케팅 발송. 메일은 배치가 나눠 보낸다. */
@RestController
@RequestMapping("/api/admin/marketing-mails")
@Tag(name = "마케팅 발송", description = "수신에 동의한 관객에게만 이메일로 보낸다 (docs/12 \"마케팅 발송\")")
public class MarketingMailController {

    private final SendMarketingMailUseCase sendMarketingMailUseCase;

    public MarketingMailController(SendMarketingMailUseCase sendMarketingMailUseCase) {
        this.sendMarketingMailUseCase = sendMarketingMailUseCase;
    }

    @Operation(summary = "마케팅 발송 화면", description = "받을 사람 수, 보낸 곳, 지난 발송.")
    @GetMapping
    public MarketingOverviewResponse overview(@CurrentAccount AccountRef account) {
        return MarketingOverviewResponse.from(sendMarketingMailUseCase.overview(account));
    }

    @Operation(summary = "나에게 먼저 보내기", description = "로그인한 관리자의 이메일로 한 통 보낸다. 수신 거부 자리에는 링크 대신 안내가 들어간다.")
    @PostMapping("/test")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sendTest(@CurrentAccount AccountRef account, @Valid @RequestBody MarketingMailRequest request) {
        sendMarketingMailUseCase.sendTest(account, request.toMail());
    }

    @Operation(summary = "동의한 사람 모두에게 보내기", description = "되돌릴 수 없다. 동의한 사람이 없으면 409 MARKETING_RECIPIENT_NOT_FOUND, 오늘 같은 제목과 본문을 "
            + "보냈으면 409 MARKETING_MAIL_ALREADY_SENT.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SendMarketingMailResponse send(@CurrentAccount AccountRef account, @Valid @RequestBody MarketingMailRequest request) {
        return new SendMarketingMailResponse(sendMarketingMailUseCase.send(account, request.toMail()));
    }
}
