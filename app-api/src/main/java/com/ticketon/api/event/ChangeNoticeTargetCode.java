package com.ticketon.api.event;

import com.ticketon.domain.event.ChangeNoticeTarget;

/** 알릴지 묻는 변경의 API 이름. */
public enum ChangeNoticeTargetCode {

    TITLE,
    INTRODUCTION,
    POSTER,
    BLOCK_NAME;

    static ChangeNoticeTargetCode from(ChangeNoticeTarget target) {
        return switch (target) {
            case TITLE -> TITLE;
            case INTRODUCTION -> INTRODUCTION;
            case POSTER -> POSTER;
            case BLOCK_NAME -> BLOCK_NAME;
        };
    }
}
