package com.ticketon.application.checkin.port.in;

import com.ticketon.domain.checkin.CheckinSignal;
import com.ticketon.domain.checkin.CheckinTicketFace;
import com.ticketon.domain.checkin.EntryJudgement;
import com.ticketon.domain.checkin.EntryResult;
import java.util.Objects;

/**
 * 검표 결과 화면. 이름과 전화번호, 입장 누계는 없다.
 *
 * @param headline 크게 보일 자리. 들어갈 수 있는 티켓이 아니면 null
 * @param detail   그 아래 작게. headline과 함께 있거나 없다
 */
public record EntryJudgementResult(EntryResult result, CheckinSignal signal, String title, String message, String headline, String detail,
        boolean canForce) {

    public EntryJudgementResult {
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(signal, "signal");
        Objects.requireNonNull(title, "title");
    }

    /** @param face 들어갈 회차가 없으면 null */
    public static EntryJudgementResult of(EntryJudgement judgement, CheckinTicketFace face) {
        return new EntryJudgementResult(judgement.result(), judgement.signal(), judgement.title(), judgement.message(),
                face == null ? null : face.headline(), face == null ? null : face.detail(), judgement.canForce());
    }
}
