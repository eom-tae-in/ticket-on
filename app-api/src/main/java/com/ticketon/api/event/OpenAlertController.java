package com.ticketon.api.event;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.event.port.in.OpenAlertCommand;
import com.ticketon.application.event.port.in.OpenAlertUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventPublicAddress;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 예매 오픈 알림 신청(docs/06 "오픈 전에도 행사 페이지는 공개"). */
@RestController
@RequestMapping("/api/audience")
@Tag(name = "오픈 알림", description = "예매가 열리면 알려 달라는 신청 (docs/06)")
public class OpenAlertController {

    private final OpenAlertUseCase openAlertUseCase;

    public OpenAlertController(OpenAlertUseCase openAlertUseCase) {
        this.openAlertUseCase = openAlertUseCase;
    }

    @Operation(summary = "신청했는지 확인", description = "행사 상세와 같은 조건으로 볼 수 있다. 암호 보호 행사를 암호 없이 열면 403 EVENT_PASSWORD_NEEDED.")
    @GetMapping("/events/{publicAddress}/open-alert")
    public OpenAlertResponse get(@CurrentAccount AccountRef account, @PathVariable String publicAddress, HttpServletRequest request) {
        return OpenAlertResponse.from(openAlertUseCase.get(commandOf(account, publicAddress, request)));
    }

    @Operation(summary = "오픈 알림 신청", description = "이미 신청했으면 그대로다. 예매 오픈을 기다리는 행사가 아니면 409 OPEN_ALERT_NOT_AVAILABLE.")
    @PutMapping("/events/{publicAddress}/open-alert")
    public OpenAlertResponse request(@CurrentAccount AccountRef account, @PathVariable String publicAddress, HttpServletRequest request) {
        return OpenAlertResponse.from(openAlertUseCase.request(commandOf(account, publicAddress, request)));
    }

    @Operation(summary = "오픈 알림 해제", description = "신청하지 않았어도 204다.")
    @DeleteMapping("/events/{publicAddress}/open-alert")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@CurrentAccount AccountRef account, @PathVariable String publicAddress, HttpServletRequest request) {
        openAlertUseCase.cancel(commandOf(account, publicAddress, request));
    }

    @Operation(summary = "오픈 알림을 신청한 행사", description = "알림이 나갔거나 취소 · 삭제된 행사는 없다.")
    @GetMapping("/open-alerts")
    public OpenAlertListResponse list(@CurrentAccount AccountRef account) {
        return OpenAlertListResponse.from(openAlertUseCase.list(account));
    }

    private static OpenAlertCommand commandOf(AccountRef account, String publicAddress, HttpServletRequest request) {
        if (!EventPublicAddress.isValid(publicAddress)) {
            throw new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소의 꼴이 아님");
        }
        EventPublicAddress address = new EventPublicAddress(publicAddress);
        return new OpenAlertCommand(account, address, EventViewingPasses.find(request, address));
    }
}
