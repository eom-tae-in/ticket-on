package com.ticketon.application.account.service;

import com.ticketon.application.account.port.out.LoginAttemptRepository;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.LoginAttemptKey;
import com.ticketon.domain.account.LoginAttempts;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** 메모리 로그인 시도 기록 저장소 — 이메일의 대소문자를 가리지 않는다. 잠금은 저장 어댑터 테스트가 본다. */
final class FakeLoginAttemptRepository implements LoginAttemptRepository {

    private final Map<LoginAttemptKey, LoginAttempts> attempts = new LinkedHashMap<>();

    @Override
    public LoginAttempts lock(LoginAttemptKey key, Instant now) {
        return attempts.computeIfAbsent(lowercase(key), created -> new LoginAttempts(created, 0, now));
    }

    @Override
    public void save(LoginAttempts changed) {
        attempts.put(lowercase(changed.key()), changed);
    }

    @Override
    public void delete(LoginAttemptKey key) {
        attempts.remove(lowercase(key));
    }

    @Override
    public void deleteAllOf(AccountKind accountKind, EmailAddress email) {
        attempts.keySet().removeIf(key -> key.accountKind() == accountKind && key.email().equals(lowercase(email)));
    }

    @Override
    public int deleteAttemptedBefore(Instant instant) {
        int before = attempts.size();
        attempts.values().removeIf(attempt -> attempt.lastAttemptedAt().isBefore(instant));
        return before - attempts.size();
    }

    private static LoginAttemptKey lowercase(LoginAttemptKey key) {
        return new LoginAttemptKey(key.accountKind(), lowercase(key.email()), key.clientAddress());
    }

    private static EmailAddress lowercase(EmailAddress email) {
        return new EmailAddress(email.value().toLowerCase(Locale.ROOT));
    }
}
