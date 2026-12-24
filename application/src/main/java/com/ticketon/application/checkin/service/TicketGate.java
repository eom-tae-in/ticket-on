package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.in.EntryJudgementResult;
import com.ticketon.application.checkin.port.out.EntryRecordRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.checkin.CheckinTicketFace;
import com.ticketon.domain.checkin.EntryJudge;
import com.ticketon.domain.checkin.EntryJudgement;
import com.ticketon.domain.checkin.EntryMethod;
import com.ticketon.domain.checkin.EntryRecord;
import com.ticketon.domain.checkin.EntryResult;
import com.ticketon.domain.checkin.ScannedQr;
import com.ticketon.domain.event.Entrance;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.event.SeatLabel;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Predicate;
import org.springframework.stereotype.Component;

/**
 * 티켓 한 장을 판정하고 통과면 기록한다 — 스캔과 수동 검색이 함께 쓴다. 부르는 쪽의 트랜잭션 안에서 돈다. 티켓 줄을 잠근 뒤 입장 기록을 읽으므로 두 입구에서
 * 같은 QR을 동시에 찍어도 한쪽만 통과하고, 취소와 겹쳐도 순서가 갈린다.
 */
@Component
class TicketGate {

    private final TicketRepository ticketRepository;
    private final EntryRecordRepository entryRecordRepository;
    private final FloorPlanRepository floorPlanRepository;

    TicketGate(TicketRepository ticketRepository, EntryRecordRepository entryRecordRepository, FloorPlanRepository floorPlanRepository) {
        this.ticketRepository = ticketRepository;
        this.entryRecordRepository = entryRecordRepository;
        this.floorPlanRepository = floorPlanRepository;
    }

    EntryJudgementResult enterByQr(CheckinDesk desk, String qrText, boolean force, Instant now) {
        return enter(desk, scan(qrText.strip()), EntryMethod.QR, force, now);
    }

    EntryJudgementResult enterByTicketId(CheckinDesk desk, long ticketId, boolean force, Instant now) {
        return enter(desk, lock(ticketId, ticket -> true), EntryMethod.MANUAL_SEARCH, force, now);
    }

    private EntryJudgementResult enter(CheckinDesk desk, ScannedQr scanned, EntryMethod method, boolean force, Instant now) {
        Entrance entrance = desk.requireEntrance();
        EntryJudgement judged = new EntryJudge(desk.event(), desk.schedule()).judge(scanned, now);
        boolean forced = force && judged.canForce();
        EntryJudgement judgement = forced ? judged.forced() : judged;
        if (!(scanned instanceof ScannedQr.Found found) || judgement.entrySessionId().isEmpty()) {
            return EntryJudgementResult.of(judgement, null);
        }
        long sessionId = judgement.entrySessionId().getAsLong();
        if (judgement.result() == EntryResult.ADMITTED) {
            entryRecordRepository.add(new EntryRecord(desk.eventId(), found.ticket().id().orElseThrow(), sessionId, entrance.id().orElseThrow(),
                    now, method, forced));
        }
        return EntryJudgementResult.of(judgement, faceOf(desk, found.ticket(), sessionId, floorPlanRepository.findByEventId(desk.eventId())));
    }

    static CheckinTicketFace faceOf(CheckinDesk desk, Ticket ticket, long sessionId, FloorPlan floorPlan) {
        Optional<SeatLabel> seatLabel = ticket.seatId().isPresent() ? Optional.of(floorPlan.labelOf(ticket.seatId().getAsLong()))
                : Optional.empty();
        return CheckinTicketFace.of(ticket, desk.schedule(), sessionId, floorPlan.zone(ticket.zoneId()).name(), seatLabel);
    }

    private ScannedQr scan(String qrText) {
        if (!QrKey.isValid(qrText)) {
            return new ScannedQr.Unknown();
        }
        QrKey key = new QrKey(qrText);
        return ticketRepository.findByCurrentQrKey(key)
                .map(ticket -> lock(ticket.id().orElseThrow(), locked -> locked.isCurrentKey(key)))
                .orElseGet(() -> ticketRepository.findByPreviousQrKey(key).isPresent() ? new ScannedQr.Reissued() : new ScannedQr.Unknown());
    }

    /** @param keyStillCurrent 잠그기를 기다리는 사이 재발행됐는지 다시 본다 */
    private ScannedQr lock(long ticketId, Predicate<Ticket> keyStillCurrent) {
        Optional<Ticket> locked = ticketRepository.findByIdForUpdate(ticketId);
        if (locked.isEmpty()) {
            return new ScannedQr.Unknown();
        }
        if (!keyStillCurrent.test(locked.get())) {
            return new ScannedQr.Reissued();
        }
        return new ScannedQr.Found(locked.get(), ticketRepository.findEventIdOf(ticketId).orElseThrow(),
                entryRecordRepository.findByTicketId(ticketId));
    }
}
