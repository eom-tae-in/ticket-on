package com.ticketon.api.event;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.event.port.in.ReportEventCommand;
import com.ticketon.application.event.port.in.ReportEventUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventPublicAddress;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 관객의 행사 신고 — 로그인해야 한다(docs/01 "신고"). */
@RestController
@RequestMapping("/api/audience/events/{publicAddress}/reports")
@Tag(name = "행사 신고", description = "주최자에게는 접수를 알리지 않는다 (docs/01 \"신고\")")
public class EventReportController {

    private final ReportEventUseCase reportEventUseCase;

    public EventReportController(ReportEventUseCase reportEventUseCase) {
        this.reportEventUseCase = reportEventUseCase;
    }

    @Operation(summary = "신고", description = "관리자의 처리 목록에 올리고 신고자에게 접수와 나중에 결과 한 줄을 이메일로 알린다. 같은 사유의 신고가 아직 확인 중이면 409 "
            + "EVENT_REPORT_ALREADY_RECEIVED, 이용 정지 중이면 409 AUDIENCE_SUSPENDED, 없는 행사면 404 EVENT_NOT_FOUND, 페이지가 내려갔으면 404 "
            + "EVENT_PAGE_TAKEN_DOWN.")
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void report(@CurrentAccount AccountRef account, @PathVariable String publicAddress, @Valid @RequestBody ReportEventRequest request) {
        if (!EventPublicAddress.isValid(publicAddress)) {
            throw new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소의 꼴이 아님");
        }
        reportEventUseCase.report(new ReportEventCommand(account, new EventPublicAddress(publicAddress), request.reason().toReason(),
                request.content()));
    }
}
