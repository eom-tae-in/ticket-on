package com.ticketon.application.admin.port.out;

import com.ticketon.application.admin.query.OrganizerContact;

/** 확인해 둔 주최자의 연락처 — 읽기 전용 나가는 포트. 공개하지 않는 정보라 등록된 제공 요청을 처리할 때만 읽는다. */
public interface OrganizerContactQueryPort {

    OrganizerContact read(long organizerId);
}
