package com.ticketon.api.account;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.api.security.SessionLogin;
import com.ticketon.application.account.port.in.WithdrawAudienceAccountCommand;
import com.ticketon.application.account.port.in.WithdrawAudienceAccountUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 관객 회원 탈퇴(docs/01 "탈퇴와 주최자 닫기"). */
@RestController
@RequestMapping("/api/audience/account/withdrawal")
@Tag(name = "관객 계정", description = "마이페이지 계정 정보 (docs/13 \"마이페이지\")")
public class AudienceWithdrawalController {

    private final WithdrawAudienceAccountUseCase withdrawAudienceAccountUseCase;
    private final SessionLogin sessionLogin;

    public AudienceWithdrawalController(WithdrawAudienceAccountUseCase withdrawAudienceAccountUseCase, SessionLogin sessionLogin) {
        this.withdrawAudienceAccountUseCase = withdrawAudienceAccountUseCase;
        this.sessionLogin = sessionLogin;
    }

    @Operation(summary = "탈퇴할 수 있는지", description = "공연 전 티켓 수를 돌려준다. 0이 아니면 탈퇴할 수 없다. 로그인하지 않았으면 401.")
    @GetMapping
    public AudienceWithdrawalResponse check(@CurrentAccount AccountRef account) {
        return AudienceWithdrawalResponse.from(withdrawAudienceAccountUseCase.check(new WithdrawAudienceAccountCommand(account)));
    }

    @Operation(summary = "회원 탈퇴", description = "이름 · 이메일 · 전화번호 · 생년월일과 알림함 · 수신 설정 · 카카오와 구글 연결 · 오픈 알림 신청을 바로 지우고 모든 "
            + "기기에서 로그아웃한다. 예매와 결제 기록은 누구의 것인지 알 수 없는 채로 5년 남는다. 이용 정지 중에도 탈퇴할 수 있지만 그 번호로는 다시 가입할 수 "
            + "없다. 공연 전 티켓이 있으면 409 AUDIENCE_HAS_UPCOMING_TICKETS, 결제가 끝나지 않은 예매가 있으면 409 AUDIENCE_PAYMENT_IN_PROGRESS, "
            + "이미 탈퇴했으면 409 AUDIENCE_WITHDRAWN.")
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@CurrentAccount AccountRef account, HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        withdrawAudienceAccountUseCase.withdraw(new WithdrawAudienceAccountCommand(account));
        sessionLogin.logOut(httpRequest, httpResponse);
    }
}
