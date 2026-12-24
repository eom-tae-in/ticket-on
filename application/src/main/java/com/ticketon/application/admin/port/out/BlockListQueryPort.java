package com.ticketon.application.admin.port.out;

import com.ticketon.application.admin.query.BlockedOrganizer;
import java.util.List;

/** 차단 목록 — 읽기 전용 나가는 포트. */
public interface BlockListQueryPort {

    /** 영구 정지한 주최자 — 최근 것부터. */
    List<BlockedOrganizer> findPermanentlySuspendedOrganizers();
}
