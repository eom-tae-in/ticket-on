package com.ticketon.domain.checkin;

/**
 * 수동 검색이 어디까지 왔는지(docs/10 "수동 검색"). 스태프가 판단하지 않게 다음에 할 일을 문구로 알려 준다. 여러 명이어도 목록은 보여 주지 않는다.
 */
public enum ManualSearchStep {

    /** 한 사람을 찾았다 — 그 사람의 표를 모두 보인다. */
    FOUND(null),

    /** 이름과 뒷 4자리가 같은 사람이 여럿이다. */
    SEVERAL_PEOPLE("같은 조건으로 찾은 분이 여러 명입니다. 전화번호 전체를 입력해 주세요."),

    /** 이름과 뒷 4자리로는 없다. */
    NOT_FOUND_BY_NAME("찾지 못했습니다. 전화번호 전체로 다시 찾아볼까요?"),

    /** 전화번호 전체로도 없다. 들여보낼지는 책임자가 정한다. */
    NOT_FOUND("찾지 못했습니다. 현장 책임자를 불러 주세요.");

    private final String message;

    ManualSearchStep(String message) {
        this.message = message;
    }

    /** 화면에 그대로 띄울 문구. 찾았으면 null. */
    public String message() {
        return message;
    }

    /** 전화번호 전체를 적는 칸을 보일지. 첫 검색으로 한 사람을 못 찾았을 때만 보인다. */
    public boolean asksPhoneNumber() {
        return this != FOUND;
    }

    /** 이름과 뒷 4자리로 찾은 사람 수의 다음 단계. */
    public static ManualSearchStep afterNameSearch(int people) {
        return switch (people) {
            case 0 -> NOT_FOUND_BY_NAME;
            case 1 -> FOUND;
            default -> SEVERAL_PEOPLE;
        };
    }
}
