package com.ticketon.application.admin.port.out;

import com.ticketon.application.admin.query.BlockedOrganizer;
import com.ticketon.application.admin.query.BlockedPhoneNumber;
import java.util.List;

/** 차단 목록 — 읽기 전용 나가는 포트. */
public interface BlockListQueryPort {

    /** 영구 정지한 주최자 — 최근 것부터. */
    List<BlockedOrganizer> findPermanentlySuspendedOrganizers();

    /** 이용 정지된 채 탈퇴한 관객의 번호 — 최근 것부터. */
    List<BlockedPhoneNumber> findBlockedPhoneNumbers();
}
