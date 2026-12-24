package com.ticketon.application.payment.port.out;

import com.ticketon.application.payment.query.HeldCompensationLine;
import java.util.List;

/** 관리자가 아직 정하지 않은 배상을 읽는다 — 나가는 포트. 불가항력으로 취소한 표의 배상이다(docs/04 "불가항력이면 배상이 없습니다"). */
public interface HeldCompensationQueryPort {

    /** 그 예매 건의 기다리는 배상 — 취소한 순서대로. 면제했거나 배상한 것은 빠진다. */
    List<HeldCompensationLine> awaitingOf(long bookingId);
}
