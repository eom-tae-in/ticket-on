package com.ticketon.application.admin.query;

import java.util.List;
import java.util.Map;

/**
 * 관리자 주최자 목록 한 쪽.
 *
 * @param total  조건에 맞는 주최자 수
 * @param counts 묶음마다의 주최자 수. 검색어와 상관없다
 */
public record OrganizerDirectoryPage(List<ListedOrganizer> organizers, int total, Map<OrganizerDirectoryFilter, Integer> counts) {
}
