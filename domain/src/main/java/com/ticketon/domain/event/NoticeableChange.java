package com.ticketon.domain.event;

import com.ticketon.domain.policy.QuantityPolicy;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 예매자에게 알릴 수 있는 변경 하나 — 바꾸기 전과 바꾼 뒤(docs/04 "예매자에게 알리기").
 *
 * @param target 무엇을 바꿨는지
 * @param before 바꾸기 전 내용. 포스터는 파일 열쇠
 * @param after  바꾼 뒤 내용. 포스터는 파일 열쇠
 */
public record NoticeableChange(ChangeNoticeTarget target, String before, String after) {

    public NoticeableChange {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(before, "before");
        Objects.requireNonNull(after, "after");
    }

    /** 이력에 쌓을 버전 가운데 알릴 수 있는 변경 — 제목 · 소개 · 포스터. 첫 버전은 바꾼 것이 아니라 뺀다. */
    public static List<NoticeableChange> of(List<EventChangeHistoryVersion> versions) {
        return versions.stream()
                .filter(version -> version.previousContent() != null)
                .flatMap(version -> targetOf(version.target()).stream()
                        .map(target -> new NoticeableChange(target, version.previousContent(), version.newContent())))
                .toList();
    }

    /** 팔린 좌석이 있는 블록의 이름을 바꾼 것. */
    public static NoticeableChange ofBlockName(BlockName before, BlockName after) {
        return new NoticeableChange(ChangeNoticeTarget.BLOCK_NAME, before.value(), after.value());
    }

    /** 알렸는지를 변경 이력에 남기는 칸인지. 회차 출연은 출연자 변경 알림으로 바꾼 것만 알린 것이다(docs/04 "출연자 변경"). */
    public static boolean recordsNotice(EventChangeHistoryTarget target) {
        return target == EventChangeHistoryTarget.SESSION_PERFORMERS || targetOf(target).isPresent();
    }

    /** 이 변경들을 저장하려면 알릴지 골라야 하는지 — 큰 변경이 하나라도 있으면 그렇다. */
    public static boolean requireDecision(List<NoticeableChange> changes) {
        return changes.stream().anyMatch(NoticeableChange::isMajor);
    }

    /** 큰 변경인지. 소개 글은 바뀐 글자가 {@link QuantityPolicy#INTRODUCTION_QUIET_EDIT_CHARACTERS}자를 넘을 때만, 나머지는 언제나 크다. */
    public boolean isMajor() {
        return target != ChangeNoticeTarget.INTRODUCTION
                || EditedCharacters.exceed(before, after, QuantityPolicy.INTRODUCTION_QUIET_EDIT_CHARACTERS);
    }

    private static Optional<ChangeNoticeTarget> targetOf(EventChangeHistoryTarget target) {
        return switch (target) {
            case TITLE -> Optional.of(ChangeNoticeTarget.TITLE);
            case INTRODUCTION -> Optional.of(ChangeNoticeTarget.INTRODUCTION);
            case POSTER -> Optional.of(ChangeNoticeTarget.POSTER);
            case VENUE_DETAILS, MAP_LINK, PUBLIC_CONTACT, SESSION_PERFORMERS -> Optional.empty();
        };
    }
}
