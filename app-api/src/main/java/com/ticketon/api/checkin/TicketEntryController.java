package com.ticketon.api.checkin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.checkin.port.in.EnterFoundTicketCommand;
import com.ticketon.application.checkin.port.in.EnterFoundTicketUseCase;
import com.ticketon.application.checkin.port.in.RecordTicketlessEntryCommand;
import com.ticketon.application.checkin.port.in.RecordTicketlessEntryUseCase;
import com.ticketon.application.checkin.port.in.ScanTicketCommand;
import com.ticketon.application.checkin.port.in.ScanTicketUseCase;
import com.ticketon.application.checkin.port.in.SearchTicketHolderCommand;
import com.ticketon.application.checkin.port.in.SearchTicketHolderUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.PhoneNumber;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/checkin")
@Tag(name = "검표", description = "스캔 판정과 입장 기록 (docs/10 \"결과 화면 — 무엇이 뜨나\")")
public class TicketEntryController {

    private final ScanTicketUseCase scanTicketUseCase;
    private final SearchTicketHolderUseCase searchTicketHolderUseCase;
    private final EnterFoundTicketUseCase enterFoundTicketUseCase;
    private final RecordTicketlessEntryUseCase recordTicketlessEntryUseCase;

    public TicketEntryController(ScanTicketUseCase scanTicketUseCase, SearchTicketHolderUseCase searchTicketHolderUseCase,
            EnterFoundTicketUseCase enterFoundTicketUseCase, RecordTicketlessEntryUseCase recordTicketlessEntryUseCase) {
        this.scanTicketUseCase = scanTicketUseCase;
        this.searchTicketHolderUseCase = searchTicketHolderUseCase;
        this.enterFoundTicketUseCase = enterFoundTicketUseCase;
        this.recordTicketlessEntryUseCase = recordTicketlessEntryUseCase;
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

    @Operation(summary = "수동 검색", description = "이름과 연락처 뒷 4자리로 찾고, 한 사람을 못 찾았을 때만 전화번호 전체를 함께 보내 다시 찾는다. 한 사람이면 "
            + "그 사람의 표를 모두 돌려준다. 여러 명이면 목록 없이 문구만 준다. 응답에 이름과 전화번호는 없다.")
    @PostMapping("/manual-searches")
    public ManualSearchResponse search(@CurrentAccount AccountRef account, @Valid @RequestBody ManualSearchRequest request,
            HttpServletRequest httpRequest) {
        return ManualSearchResponse.from(searchTicketHolderUseCase.search(new SearchTicketHolderCommand(
                CheckinDeviceSession.of(account, httpRequest), request.name(), request.lastFourDigits(),
                request.phoneNumber() == null ? null : PhoneNumber.of(request.phoneNumber()))));
    }

    @Operation(summary = "찾은 표 입장 처리", description = "수동 검색으로 찾은 표를 QR 스캔과 똑같이 판정하고 기록한다. 검표 수단만 수동 검색으로 남는다.")
    @PostMapping("/manual-entries")
    public EntryJudgementResponse enterFound(@CurrentAccount AccountRef account, @Valid @RequestBody EnterFoundTicketRequest request,
            HttpServletRequest httpRequest) {
        return EntryJudgementResponse.from(enterFoundTicketUseCase.enter(
                new EnterFoundTicketCommand(CheckinDeviceSession.of(account, httpRequest), request.ticketId(), request.force())));
    }

    @Operation(summary = "티켓 없이 입장 처리 (운영진)", description = "못 찾은 관객을 들여보내고 오늘 회차에 인원 · 사유 · 입구 · 처리한 운영진을 남긴다. 관객 "
            + "이름은 받지 않는다. 검표 계정이면 403 TICKETLESS_ENTRY_STAFF_ONLY, 오늘 회차가 없으면 409 TICKETLESS_ENTRY_NO_SESSION_TODAY.")
    @PostMapping("/ticketless-entries")
    @ResponseStatus(HttpStatus.CREATED)
    public void enterWithoutTicket(@CurrentAccount AccountRef account, @Valid @RequestBody TicketlessEntryRequest request,
            HttpServletRequest httpRequest) {
        recordTicketlessEntryUseCase.record(new RecordTicketlessEntryCommand(CheckinDeviceSession.of(account, httpRequest),
                request.headCount(), request.reason(), request.reasonDetail()));
    }
}
