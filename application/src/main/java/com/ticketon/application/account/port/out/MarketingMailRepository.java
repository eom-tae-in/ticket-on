package com.ticketon.application.account.port.out;

import com.ticketon.application.account.query.AddedMarketingMail;
import com.ticketon.application.account.query.SentMarketingMail;
import com.ticketon.application.account.query.WaitingMarketingMail;
import com.ticketon.domain.notification.MarketingMail;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** 광고 메일과 아직 받지 못한 사람. */
public interface MarketingMailRepository {

    /** 마케팅 수신에 동의한 활동 중 관객 수. */
    int countRecipients();

    /** 그 시각부터 같은 제목과 본문으로 보낸 것이 있는지. */
    boolean existsSame(MarketingMail mail, Instant since);

    /** 지금 동의한 활동 중 관객 모두를 받을 사람으로 적어 둔다. 받을 사람이 없으면 저장하지 않고 비어 있다. */
    Optional<AddedMarketingMail> add(MarketingMail mail, long adminAccountId, Instant now);

    /** 최근에 보낸 것부터. */
    List<SentMarketingMail> findRecent(int limit);

    /** 아직 받지 못한 사람 — 먼저 보낸 메일부터. */
    List<WaitingMarketingMail> findWaiting(int limit);

    /** 그 사람 몫을 지운다. 다른 작업이 먼저 지웠으면 false다. */
    boolean removeWaiting(WaitingMarketingMail waiting);
}
