package com.ticketon.application.admin.port.out;

import com.ticketon.application.admin.query.AudienceFacts;
import java.time.Instant;

/** 사용자 찾기 — 읽기 전용 나가는 포트. */
public interface AudienceFactsQueryPort {

    /** @param reportsSince 이때부터 받은 신고를 센다 */
    AudienceFacts read(long audienceAccountId, Instant reportsSince);
}
