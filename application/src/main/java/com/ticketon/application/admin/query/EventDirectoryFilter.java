package com.ticketon.application.admin.query;

/** 관리자 행사 목록에서 고르는 묶음. */
public enum EventDirectoryFilter {

    /** 작성 중과 비공개까지 모두. 삭제한 행사는 없다. */
    ALL,

    /** 판매 중. */
    ON_SALE,

    /** 판매 중단. */
    SALES_PAUSED,

    /** 관리자가 페이지를 내린 행사. */
    TAKEN_DOWN,

    /** 카테고리로 "기타"를 고른 행사. */
    OTHER_CATEGORY
}
