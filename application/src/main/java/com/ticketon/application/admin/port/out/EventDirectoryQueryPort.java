package com.ticketon.application.admin.port.out;

import com.ticketon.application.admin.query.EventDirectoryFilter;
import com.ticketon.application.admin.query.EventDirectoryPage;
import com.ticketon.application.admin.query.OtherGenre;
import java.util.List;

/** 관리자 행사 목록 — 읽기 전용 나가는 포트. 삭제한 행사와 새 배치도 초안은 없다. */
public interface EventDirectoryQueryPort {

    /**
     * 최근에 만든 행사부터.
     *
     * @param keyword 행사 이름이나 주최자 이름의 일부. 없으면 null
     */
    EventDirectoryPage find(EventDirectoryFilter filter, String keyword, int offset, int limit);

    /** 많이 쓴 장르부터. 이미 정식 카테고리가 된 이름은 뺀다. */
    List<OtherGenre> findOtherGenres();
}
