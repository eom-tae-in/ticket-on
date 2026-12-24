package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.EventCategory;

/** "기타"에 적힌 장르를 정식 카테고리로 올린다(docs/03 "카테고리"). 이미 만든 행사의 카테고리는 바꾸지 않는다. */
public interface PromoteCategoryUseCase {

    void promote(AccountRef admin, EventCategory category);
}
