package com.ticketon.application.account.query;

import java.time.Instant;

/**
 * 보낸 광고 메일 한 건.
 *
 * @param recipients 받을 사람 수
 * @param waiting    아직 보내지 않은 사람 수
 */
public record SentMarketingMail(long id, String title, int recipients, int waiting, Instant requestedAt) {
}
