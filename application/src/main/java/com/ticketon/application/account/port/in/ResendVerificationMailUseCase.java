package com.ticketon.application.account.port.in;

/**
 * 인증 메일 다시 보내기 — 들어오는 포트(docs/01 "인증 메일을 못 받았을 때"). 그 이메일의 가입이 인증을 기다리고 있으면 새 링크를 보내고 앞의
 * 링크를 대체한다. 유효 시간은 새 링크를 보낸 때부터 다시 센다.
 * <p>
 * <b>부른 쪽에는 무엇을 했는지 알리지 않는다.</b> 가입한 적 없는 이메일이든 이미 인증한 계정이든 같은 안내를 해야 한다 — 답이 다르면 이메일을
 * 넣어 보며 가입자를 알아낼 수 있다. 비밀번호 찾기({@link RequestPasswordResetUseCase})와 같은 까닭으로 들어오는 어댑터가 응답과 떼어 부른다.
 */
public interface ResendVerificationMailUseCase {

    /**
     * @throws IllegalStateException 메일을 보내지 못했으면 — 새 링크를 되돌려 앞의 링크를 그대로 쓸 수 있다
     */
    void resend(ResendVerificationMailCommand command);
}
