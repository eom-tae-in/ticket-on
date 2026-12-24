package com.ticketon.application.account.port.out;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** 마케팅 수신 동의 2년 재확인 기록. */
public interface MarketingReconfirmationRepository {

    /** 지금 동의한 상태이고, 동의와 마지막 안내가 모두 그 시각보다 앞선 계정. */
    List<Long> findDueAccountIds(Instant cutoff);

    Optional<Instant> findLastNotifiedAt(long audienceAccountId);

    void add(long audienceAccountId, Instant notifiedAt);
}
