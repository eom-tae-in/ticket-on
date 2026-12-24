package com.ticketon.application.admin.query;

import java.util.List;
import java.util.Map;

/**
 * 관리자 행사 목록 한 쪽.
 *
 * @param total  조건에 맞는 행사 수
 * @param counts 묶음마다의 행사 수. 검색어와 상관없다
 */
public record EventDirectoryPage(List<ListedEvent> events, int total, Map<EventDirectoryFilter, Integer> counts) {
}
