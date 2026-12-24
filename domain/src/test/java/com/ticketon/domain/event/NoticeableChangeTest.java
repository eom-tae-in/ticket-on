package com.ticketon.domain.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("예매자에게 알릴 변경 (docs/04 \"예매자에게 알리기\")")
class NoticeableChangeTest {

    private static final String INTRODUCTION = "가을밤에 어울리는 어쿠스틱 공연입니다. ".repeat(100);

    private static boolean isMajorIntroduction(String before, String after) {
        return new NoticeableChange(ChangeNoticeTarget.INTRODUCTION, before, after).isMajor();
    }

    @Test
    @DisplayName("소개 글은 지운 글자와 넣은 글자를 더해 20자까지 조용히, 21자부터 묻는다")
    void introductionBoundary() {
        assertThat(isMajorIntroduction(INTRODUCTION, INTRODUCTION + "가".repeat(20))).isFalse();
        assertThat(isMajorIntroduction(INTRODUCTION, INTRODUCTION + "가".repeat(21))).isTrue();
        assertThat(isMajorIntroduction(INTRODUCTION + "나".repeat(10), INTRODUCTION + "가".repeat(10))).isFalse();
        assertThat(isMajorIntroduction(INTRODUCTION + "나".repeat(10), INTRODUCTION + "가".repeat(11))).isTrue();
        assertThat(isMajorIntroduction("가".repeat(21), "")).isTrue();
        assertThat(isMajorIntroduction("", "가".repeat(20))).isFalse();
    }

    @Test
    @DisplayName("떨어진 곳을 여러 군데 고쳐도 모두 더한다. 이모지는 한 글자다")
    void scatteredEdits() {
        String before = "주연 김배우, 조연 박배우, 연출 최연출";
        assertThat(isMajorIntroduction(before, "주연 이배우, 조연 윤배우, 연출 한연출")).isFalse();
        assertThat(isMajorIntroduction("a1b2c3d4e5f6g7h8i9j0k", "aXbXcXdXeXfXgXhXiXjXk")).isFalse();
        assertThat(isMajorIntroduction("a1b2c3d4e5f6g7h8i9j0k", "aXbXcXdXeXfXgXhXiXjXkX")).isTrue();
        assertThat(isMajorIntroduction("", "🎵".repeat(20))).isFalse();
    }

    @Test
    @DisplayName("제목 · 소개 · 포스터만 알릴 거리다. 첫 버전과 지도 링크 · 출연은 아니다. 제목은 한 글자만 바뀌어도 묻는다")
    void targets() {
        List<NoticeableChange> changes = NoticeableChange.of(List.of(
                new EventChangeHistoryVersion(EventChangeHistoryTarget.TITLE, null, "새벽의 끝", "새벽의 끗"),
                new EventChangeHistoryVersion(EventChangeHistoryTarget.MAP_LINK, null, "https://a.example", "https://b.example"),
                EventChangeHistoryVersion.first(EventChangeHistoryTarget.INTRODUCTION, "소개")));

        assertThat(changes).containsExactly(new NoticeableChange(ChangeNoticeTarget.TITLE, "새벽의 끝", "새벽의 끗"));
        assertThat(NoticeableChange.requireDecision(changes)).isTrue();
        assertThat(NoticeableChange.requireDecision(List.of())).isFalse();
        assertThat(NoticeableChange.requireDecision(
                List.of(new NoticeableChange(ChangeNoticeTarget.INTRODUCTION, "공연 입니다", "공연입니다")))).isFalse();
    }
}
