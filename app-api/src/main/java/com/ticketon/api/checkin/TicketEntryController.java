package com.ticketon.api.checkin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.checkin.port.in.ScanTicketCommand;
import com.ticketon.application.checkin.port.in.ScanTicketUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checkin")
@Tag(name = "검표", description = "스캔 판정과 입장 기록 (docs/10 \"결과 화면 — 무엇이 뜨나\")")
public class TicketEntryController {

    private final ScanTicketUseCase scanTicketUseCase;

    public TicketEntryController(ScanTicketUseCase scanTicketUseCase) {
        this.scanTicketUseCase = scanTicketUseCase;
    }

    @Operation(summary = "QR 스캔", description = "판정 결과를 200으로 돌려준다. 막힌 티켓도 200이다. 통과면 이 기기의 입구로 입장을 기록한다. 이미 입장한 "
            + "티켓은 기록하지 않고 경고하며, force로 다시 보내면 강제 통과로 기록한다. 응답에 이름 · 전화번호 · 입장 누계는 없다. 입구를 고르지 않았으면 409 "
            + "CHECKIN_ENTRANCE_NOT_CHOSEN, 마지막 회차가 끝났으면 409 CHECKIN_CLOSED.")
    @PostMapping("/scans")
    public EntryJudgementResponse scan(@CurrentAccount AccountRef account, @Valid @RequestBody ScanTicketRequest request,
            HttpServletRequest httpRequest) {
        return EntryJudgementResponse.from(scanTicketUseCase.scan(
                new ScanTicketCommand(CheckinDeviceSession.of(account, httpRequest), request.qrText(), request.force())));
    }
}
