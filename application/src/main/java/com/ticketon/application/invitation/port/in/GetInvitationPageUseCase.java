package com.ticketon.application.invitation.port.in;

/** 초대권 링크 페이지를 연다(docs/09 "단체 링크 화면") — 들어오는 포트. 로그인이 필요 없다. */
public interface GetInvitationPageUseCase {

    /**
     * @param linkKey 링크 주소의 열쇠
     * @throws com.ticketon.domain.error.NotFoundException 아무 초대권도 가리키지 않으면
     */
    InvitationPageResult get(String linkKey);
}
