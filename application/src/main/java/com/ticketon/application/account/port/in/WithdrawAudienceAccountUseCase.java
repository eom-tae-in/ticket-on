package com.ticketon.application.account.port.in;

/**
 * 관객 회원 탈퇴(docs/01 "탈퇴와 주최자 닫기"). 개인정보와 알림함 · 수신 설정 · 로그인 연결 · 오픈 알림 신청을 바로 지우고 세션을 모두 끊는다. 예매 ·
 * 티켓 · 결제 기록은 누구의 것인지 알 수 없는 채로 남는다. 번호는 풀리지만, 이용 정지 중이었으면 차단 목록에 남는다.
 */
public interface WithdrawAudienceAccountUseCase {

    /** 탈퇴 화면에 보일 것 — 지금 탈퇴할 수 있는지. */
    AudienceWithdrawalCheckResult check(WithdrawAudienceAccountCommand command);

    /**
     * @throws com.ticketon.domain.error.RuleViolationException 공연 전 티켓이 있거나, 결제가 끝나지 않은 예매가 있거나, 이미 탈퇴했으면
     */
    void withdraw(WithdrawAudienceAccountCommand command);
}
