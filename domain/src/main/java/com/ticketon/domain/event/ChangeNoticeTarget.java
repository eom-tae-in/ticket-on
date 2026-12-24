package com.ticketon.domain.event;

/** 바꿀 때 "예매자에게 알릴까요?"를 묻는 것(docs/04 "예매자에게 알리기"). */
public enum ChangeNoticeTarget {

    TITLE("제목"),
    INTRODUCTION("소개 글"),
    POSTER("포스터"),

    /** 팔린 좌석이 있는 블록의 이름. 변경 이력을 남기지 않으므로 알렸는지도 기록하지 않는다(docs/02). */
    BLOCK_NAME("블록 이름");

    private final String label;

    ChangeNoticeTarget(String label) {
        this.label = label;
    }

    /** 알림과 창에 보이는 이름. */
    public String label() {
        return label;
    }
}
