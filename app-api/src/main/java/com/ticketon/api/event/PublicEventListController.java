package com.ticketon.api.event;

import com.ticketon.application.event.port.in.GetEventCategoriesUseCase;
import com.ticketon.application.event.port.in.GetPublicEventListQuery;
import com.ticketon.application.event.port.in.GetPublicEventListUseCase;
import com.ticketon.application.event.query.PublicEventListCondition;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.text.Normalizer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 공개 행사 목록 — 로그인 없이 누구나 연다(docs/13 "목록 화면"). */
@RestController
@RequestMapping("/api/public")
@Tag(name = "공개 — 행사 찾기", description = "로그인 없이 보는 행사 목록과 상세 (docs/13 \"1. 공개 영역\")")
public class PublicEventListController {

    private static final int KEYWORD_MAXIMUM_LENGTH = 100;

    private static final int PAGE_MAXIMUM = 1000;

    private final GetPublicEventListUseCase getPublicEventListUseCase;
    private final GetEventCategoriesUseCase getEventCategoriesUseCase;

    public PublicEventListController(GetPublicEventListUseCase getPublicEventListUseCase, GetEventCategoriesUseCase getEventCategoriesUseCase) {
        this.getPublicEventListUseCase = getPublicEventListUseCase;
        this.getEventCategoriesUseCase = getEventCategoriesUseCase;
    }

    @Operation(summary = "공개 행사 목록", description = "공개 수준이 '공개'이고 판매 대기 · 판매 중 · 판매 중단이면서 아직 예매할 수 있는 회차가 남은 행사. "
            + "링크 전용 · 암호 보호 · 판매가 끝난 행사 · 취소된 행사는 나오지 않는다. 공연일순(기본)은 아직 예매할 수 있는 가장 가까운 회차 날짜부터, "
            + "최신 등록순은 판매 시작을 누른 시각이 늦은 것부터.")
    @GetMapping("/events")
    public PublicEventListResponse list(
            @Parameter(description = "유형") @RequestParam(required = false) EventTypeCode type,
            @Parameter(description = "카테고리 이름 — 정식 카테고리나 '기타'") @RequestParam(required = false) String category,
            @Parameter(description = "행사명 · 주최자명에서 찾을 말")
            @RequestParam(required = false) @Size(max = KEYWORD_MAXIMUM_LENGTH, message = "검색어는 100자까지 적을 수 있습니다.") String keyword,
            @Parameter(description = "정렬") @RequestParam(defaultValue = "SESSION_DATE") PublicEventSortCode sort,
            @Parameter(description = "몇째 쪽인지 — 1부터")
            @RequestParam(defaultValue = "1") @Min(value = 1, message = "쪽은 1부터입니다.")
            @Max(value = PAGE_MAXIMUM, message = "쪽이 너무 큽니다.") int page) {
        PublicEventListCondition condition = new PublicEventListCondition(type == null ? null : type.toEventType(), textOrNull(category),
                textOrNull(keyword), sort.toSort());
        return PublicEventListResponse.from(getPublicEventListUseCase.get(new GetPublicEventListQuery(condition, page)));
    }

    @Operation(summary = "행사 카테고리", description = "목록의 카테고리 필터에 쓰는 정식 카테고리를 유형마다 보여 줄 순서대로 돌려준다. 화면은 유형마다 끝에 "
            + "otherCategoryName(\"기타\")을 붙인다.")
    @GetMapping("/event-categories")
    public EventCategoriesResponse categories() {
        return EventCategoriesResponse.from(getEventCategoriesUseCase.get());
    }

    /** 저장된 이름과 같은 꼴(NFC)로 맞춘다 — 맥에서 붙여 넣은 글은 자모가 풀려 있다. 비어 있으면 거르지 않는다. */
    private static String textOrNull(String text) {
        return text == null || text.isBlank() ? null : Normalizer.normalize(text.strip(), Normalizer.Form.NFC);
    }
}
