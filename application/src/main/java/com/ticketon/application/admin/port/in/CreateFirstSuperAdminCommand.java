package com.ticketon.application.admin.port.in;

/**
 * 맨 처음 최고 관리자 만들기 입력 — 서버 설정에 적은 그대로다. 최고 관리자가 이미 있으면 보지 않으므로 형식은 만들 때 확인한다.
 *
 * @param email    이메일 — 로그인 아이디. 적지 않았으면 비어 있거나 null
 * @param password 비밀번호 원문 — 해시로 바꾸는 데만 쓴다. 문자열로 바꾸면 가린다. 적지 않았으면 비어 있거나 null
 */
public record CreateFirstSuperAdminCommand(String email, String password) {

    /** 둘 다 적지 않았는지. */
    public boolean isEmpty() {
        return isBlank(email) && isBlank(password);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @Override
    public String toString() {
        return "CreateFirstSuperAdminCommand[****]";
    }
}
