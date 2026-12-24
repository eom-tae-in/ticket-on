package com.ticketon.domain.account;

import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.TimePolicy;
import java.time.Instant;
import java.util.Optional;

/** 마케팅 수신 동의의 2년 재확인 시점(docs/12 "마케팅 발송", docs/99 A-6). 동의한 날이나 마지막 안내에서 2년이 된 날부터 안내한다. */
public final class MarketingReconfirmation {

    private MarketingReconfirmation() {
    }

    /** 이 시각보다 앞서 동의했거나 안내받은 사람은 재확인할 때가 됐다. */
    public static Instant cutoff(Instant now) {
        return KoreanTime.startOfDay(KoreanTime.toDate(now).minus(TimePolicy.MARKETING_RECONFIRMATION_INTERVAL).plusDays(1));
    }

    /**
     * @param agreedAt       지금 동의의 일시
     * @param lastNotifiedAt 마지막으로 재확인을 안내한 시각. 없으면 비어 있다
     */
    public static boolean isDue(Instant agreedAt, Optional<Instant> lastNotifiedAt, Instant now) {
        Instant latest = lastNotifiedAt.filter(agreedAt::isBefore).orElse(agreedAt);
        return latest.isBefore(cutoff(now));
    }
}
