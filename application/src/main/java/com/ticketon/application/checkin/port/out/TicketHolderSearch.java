package com.ticketon.application.checkin.port.out;

import com.ticketon.domain.account.PhoneNumber;
import java.util.List;
import java.util.Set;

/**
 * 표를 가진 사람 찾기 — 이 행사의 취소되지 않은 티켓 중에서 예매한 관객의 계정과 초대권에 적은 받는 사람을 함께 본다(docs/10 "수동 검색"). 같은 전화번호면 한
 * 사람이다. 번호 하나에 계정 하나이기 때문이다.
 */
public interface TicketHolderSearch {

    /** 이름과 연락처 뒷 4자리가 같은 사람들의 전화번호. 이름은 띄어쓰기와 대소문자를 가리지 않는다. */
    Set<PhoneNumber> findPhoneNumbers(long eventId, String name, String lastFourDigits);

    /** 그 번호를 가진 사람의 티켓 id — 예매 건·초대권과 순번 순서대로. */
    List<Long> findTicketIds(long eventId, PhoneNumber phoneNumber);
}
