package com.ticketon.application.admin.query;

import com.ticketon.domain.account.OAuthProvider;
import java.util.List;

/**
 * 사용자 찾기가 계정과 함께 보이는 것.
 *
 * @param linkedProviders 연결한 소셜 로그인
 * @param recentReports   최근에 낸 신고 수
 */
public record AudienceFacts(List<OAuthProvider> linkedProviders, int recentReports) {
}
