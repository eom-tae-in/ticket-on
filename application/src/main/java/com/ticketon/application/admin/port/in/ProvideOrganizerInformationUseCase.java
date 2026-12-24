package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.organizer.InformationProvisionGround;
import com.ticketon.domain.organizer.OrganizerErrorCode;

/**
 * 분쟁이 생긴 예매의 관객에게 비사업자 주최자의 이름과 연락처를 준다(docs/01 "판매자 정보"). 요청을 등록해야 연락처가 보이고, 제공할 때 근거를 고른다.
 * 모두 조작 기록에 남는다.
 */
public interface ProvideOrganizerInformationUseCase {

    /**
     * @param requester  요청한 곳
     * @param caseNumber 사건번호. 없으면 null
     * @return 요청 id
     * @throws com.ticketon.domain.error.RuleViolationException 사업자 주최자거나({@link OrganizerErrorCode#ORGANIZER_INFORMATION_ALREADY_PUBLIC})
     *                                                          관객이 탈퇴했으면({@link OrganizerErrorCode#INFORMATION_RECIPIENT_WITHDRAWN})
     */
    long register(AccountRef admin, long bookingId, String requester, String caseNumber);

    /** @throws com.ticketon.domain.error.NotFoundException 없으면({@link OrganizerErrorCode#INFORMATION_REQUEST_NOT_FOUND}) */
    OrganizerInformationReviewResult review(AccountRef admin, long requestId);

    /** 관객에게 메일로 보내고 기록한다. */
    void provide(AccountRef admin, long requestId, InformationProvisionGround ground);

    void reject(AccountRef admin, long requestId, String reason);
}
