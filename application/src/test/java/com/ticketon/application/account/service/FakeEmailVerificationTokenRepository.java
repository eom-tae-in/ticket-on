package com.ticketon.application.account.service;

import com.ticketon.application.account.port.out.EmailVerificationTokenRepository;
import com.ticketon.domain.account.EmailVerificationToken;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 메모리 이메일 인증 링크 저장소. */
final class FakeEmailVerificationTokenRepository implements EmailVerificationTokenRepository {

    private final List<EmailVerificationToken> tokens = new ArrayList<>();

    List<EmailVerificationToken> savedTokens() {
        return List.copyOf(tokens);
    }

    @Override
    public void add(EmailVerificationToken token) {
        tokens.add(token);
    }

    @Override
    public void replaceTokensOf(long audienceAccountId, Instant replacedAt) {
        tokens.replaceAll(token -> token.audienceAccountId() != audienceAccountId || token.replacedAt().isPresent() ? token
                : new EmailVerificationToken(token.value(), token.audienceAccountId(), token.issuedAt(), token.expiresAt(),
                        Optional.of(replacedAt)));
    }

    @Override
    public Optional<EmailVerificationToken> findByValue(String value) {
        return tokens.stream().filter(token -> token.value().equals(value)).findFirst();
    }

    @Override
    public boolean existsIssuedAfter(long audienceAccountId, Instant instant) {
        return tokens.stream().anyMatch(token -> token.audienceAccountId() == audienceAccountId
                && token.issuedAt().isAfter(instant));
    }
}
