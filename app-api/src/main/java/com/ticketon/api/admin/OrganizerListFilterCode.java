package com.ticketon.api.admin;

import com.ticketon.application.admin.query.OrganizerDirectoryFilter;
import io.swagger.v3.oas.annotations.media.Schema;

/** 관리자 주최자 목록의 묶음. */
@Schema(description = "ALL 전체, ACTIVE 활동 중, SUSPENDED 정지, CLOSED 닫힘, WITH_RECEIVABLE 미수금 있음")
public enum OrganizerListFilterCode {
    ALL, ACTIVE, SUSPENDED, CLOSED, WITH_RECEIVABLE;

    OrganizerDirectoryFilter toFilter() {
        return switch (this) {
            case ALL -> OrganizerDirectoryFilter.ALL;
            case ACTIVE -> OrganizerDirectoryFilter.ACTIVE;
            case SUSPENDED -> OrganizerDirectoryFilter.SUSPENDED;
            case CLOSED -> OrganizerDirectoryFilter.CLOSED;
            case WITH_RECEIVABLE -> OrganizerDirectoryFilter.WITH_RECEIVABLE;
        };
    }
}
