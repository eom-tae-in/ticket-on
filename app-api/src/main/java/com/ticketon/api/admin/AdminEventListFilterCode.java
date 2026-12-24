package com.ticketon.api.admin;

import com.ticketon.application.admin.query.EventDirectoryFilter;
import io.swagger.v3.oas.annotations.media.Schema;

/** 관리자 행사 목록의 묶음. */
@Schema(description = "ALL 전체, ON_SALE 판매 중, SALES_PAUSED 판매 중단, TAKEN_DOWN 내린 페이지, OTHER_CATEGORY 기타 카테고리")
public enum AdminEventListFilterCode {
    ALL, ON_SALE, SALES_PAUSED, TAKEN_DOWN, OTHER_CATEGORY;

    EventDirectoryFilter toFilter() {
        return switch (this) {
            case ALL -> EventDirectoryFilter.ALL;
            case ON_SALE -> EventDirectoryFilter.ON_SALE;
            case SALES_PAUSED -> EventDirectoryFilter.SALES_PAUSED;
            case TAKEN_DOWN -> EventDirectoryFilter.TAKEN_DOWN;
            case OTHER_CATEGORY -> EventDirectoryFilter.OTHER_CATEGORY;
        };
    }
}
