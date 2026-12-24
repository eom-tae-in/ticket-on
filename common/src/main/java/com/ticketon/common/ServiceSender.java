package com.ticketon.common;

import java.util.Objects;

/**
 * 광고 메일에 적는 보낸 곳. 정보통신망법이 이름과 연락처를 적으라고 한다(docs/12 "마케팅 발송"). 연락처는 배포마다 달라 실행 모듈이 설정에서
 * 읽어 빈으로 만든다.
 *
 * @param name    서비스 이름
 * @param contact 문의를 받는 이메일
 */
public record ServiceSender(String name, String contact) {

    public static final String SERVICE_NAME = "ticket-on";

    public ServiceSender {
        requireText(name, "name");
        requireText(contact, "contact");
    }

    public static ServiceSender withContact(String contact) {
        return new ServiceSender(SERVICE_NAME, contact.strip());
    }

    /** 메일 끝에 적는 "이름 · 연락처". */
    public String signature() {
        return name + " · " + contact;
    }

    private static void requireText(String text, String field) {
        if (Objects.requireNonNull(text, field).isBlank()) {
            throw new IllegalArgumentException("보낸 곳에 빈 값을 둘 수 없습니다: " + field);
        }
    }
}
