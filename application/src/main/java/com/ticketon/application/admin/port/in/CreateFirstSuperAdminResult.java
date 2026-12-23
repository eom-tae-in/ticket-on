package com.ticketon.application.admin.port.in;

/** 맨 처음 최고 관리자 만들기 결과. */
public enum CreateFirstSuperAdminResult {

    /** 만들었다. */
    CREATED,

    /** 최고 관리자가 이미 있어 서버 설정을 보지 않았다. */
    ALREADY_EXISTS,

    /** 최고 관리자가 없는데 서버 설정도 비어 있다 — 아무도 관리자 화면에 들어갈 수 없다. */
    NOT_CONFIGURED
}
