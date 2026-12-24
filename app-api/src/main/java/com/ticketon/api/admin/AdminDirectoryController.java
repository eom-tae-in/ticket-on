package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.BrowseDirectoryUseCase;
import com.ticketon.application.admin.port.in.PromoteCategoryUseCase;
import com.ticketon.application.admin.port.in.ResetPublicProfileUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.EventCategory;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 관리자가 주최자 · 행사 · 운영진을 찾아보고 부적절한 공개 정보를 초기화한다. 초기화와 승격은 조작 기록에 남는다. */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "주최자 · 행사 · 운영진 찾기", description = "비공개 행사와 닫힌 주최자까지 모두 본다 (docs/13 \"플랫폼 관리자\")")
public class AdminDirectoryController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";
    private static final String KEYWORD_MESSAGE = "검색어는 254자까지 적을 수 있습니다.";
    private static final int KEYWORD_MAXIMUM_LENGTH = 254;
    private static final int PAGE_MAXIMUM = 10_000;

    private final BrowseDirectoryUseCase browseDirectoryUseCase;
    private final ResetPublicProfileUseCase resetPublicProfileUseCase;
    private final PromoteCategoryUseCase promoteCategoryUseCase;

    public AdminDirectoryController(BrowseDirectoryUseCase browseDirectoryUseCase, ResetPublicProfileUseCase resetPublicProfileUseCase,
            PromoteCategoryUseCase promoteCategoryUseCase) {
        this.browseDirectoryUseCase = browseDirectoryUseCase;
        this.resetPublicProfileUseCase = resetPublicProfileUseCase;
        this.promoteCategoryUseCase = promoteCategoryUseCase;
    }

    @Operation(summary = "주최자 목록", description = "닫힌 주최자와 영구 정지한 주최자까지 보인다. 심사 중인 주최자는 처리 목록에 있다.")
    @GetMapping("/organizers")
    public OrganizerListResponse organizers(@CurrentAccount AccountRef account,
            @Parameter(description = "묶음") @RequestParam(defaultValue = "ALL") OrganizerListFilterCode filter,
            @Parameter(description = "주최자 이름의 일부나 소유자 이메일 전체") @RequestParam(required = false)
            @Size(max = KEYWORD_MAXIMUM_LENGTH, message = KEYWORD_MESSAGE) String keyword,
            @Parameter(description = "쪽 — 1부터") @RequestParam(defaultValue = "1") @Min(value = 1, message = "쪽은 1부터입니다.")
            @Max(value = PAGE_MAXIMUM, message = "쪽이 너무 큽니다.") int page) {
        return OrganizerListResponse.from(browseDirectoryUseCase.organizers(account, filter.toFilter(), keyword, page));
    }

    @Operation(summary = "주최자 상세", description = "운영진 · 행사 · 취소 · 소유자와 이름 변경 · 미수금 · 운영진 조작 이력. 없으면 404 ORGANIZER_NOT_FOUND.")
    @GetMapping("/organizers/{organizerId}")
    public OrganizerDossierResponse organizer(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long organizerId) {
        return OrganizerDossierResponse.from(browseDirectoryUseCase.organizer(account, organizerId));
    }

    @Operation(summary = "주최자 로고 초기화", description = "로고를 지우고 운영진 전원에게 메일을 보낸다. 로고가 없으면 404 ORGANIZER_LOGO_NOT_FOUND.")
    @PostMapping("/organizers/{organizerId}/logo-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetLogo(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long organizerId) {
        resetPublicProfileUseCase.resetLogo(account, organizerId);
    }

    @Operation(summary = "행사 목록", description = "작성 중과 비공개까지 모두 보인다. 삭제한 행사는 없다. 페이지는 /api/admin/event-pages로 연다.")
    @GetMapping("/events")
    public AdminEventListResponse events(@CurrentAccount AccountRef account,
            @Parameter(description = "묶음") @RequestParam(defaultValue = "ALL") AdminEventListFilterCode filter,
            @Parameter(description = "행사 이름이나 주최자 이름의 일부") @RequestParam(required = false)
            @Size(max = KEYWORD_MAXIMUM_LENGTH, message = KEYWORD_MESSAGE) String keyword,
            @Parameter(description = "쪽 — 1부터") @RequestParam(defaultValue = "1") @Min(value = 1, message = "쪽은 1부터입니다.")
            @Max(value = PAGE_MAXIMUM, message = "쪽이 너무 큽니다.") int page) {
        return AdminEventListResponse.from(browseDirectoryUseCase.events(account, filter.toFilter(), keyword, page));
    }

    @Operation(summary = "기타 카테고리", description = "주최자가 기타를 고르고 적은 장르를 많이 쓴 것부터.")
    @GetMapping("/other-genres")
    public OtherGenresResponse otherGenres(@CurrentAccount AccountRef account) {
        return OtherGenresResponse.from(browseDirectoryUseCase.otherGenres(account));
    }

    @Operation(summary = "카테고리 승격", description = "그 유형의 정식 카테고리로 더한다. 이미 만든 행사는 바꾸지 않는다. 이미 있으면 409 EVENT_CATEGORY_ALREADY_EXISTS.")
    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void promoteCategory(@CurrentAccount AccountRef account, @Valid @RequestBody PromoteCategoryRequest request) {
        promoteCategoryUseCase.promote(account, EventCategory.of(request.type().toEventType(), request.name()));
    }

    @Operation(summary = "운영진 찾기", description = "닉네임이나 이메일 전체가 같은 운영진을 찾는다. 없으면 404 STAFF_NOT_FOUND.")
    @PostMapping("/staff/search")
    public FoundStaffResponse staff(@CurrentAccount AccountRef account, @Valid @RequestBody AdminSearchRequest request) {
        return FoundStaffResponse.from(browseDirectoryUseCase.staff(account, request.keyword()));
    }

    @Operation(summary = "닉네임 초기화", description = "랜덤 닉네임으로 바꾸고 그 사람에게 메일을 보낸다. 없거나 탈퇴했으면 404 STAFF_NOT_FOUND.")
    @PostMapping("/staff/{staffAccountId}/nickname-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetNickname(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long staffAccountId) {
        resetPublicProfileUseCase.resetNickname(account, staffAccountId);
    }

    @Operation(summary = "소개 초기화", description = "한 줄 소개를 비우고 그 사람에게 메일을 보낸다. 이미 비었으면 404 STAFF_INTRODUCTION_NOT_FOUND.")
    @PostMapping("/staff/{staffAccountId}/introduction-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetIntroduction(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long staffAccountId) {
        resetPublicProfileUseCase.resetIntroduction(account, staffAccountId);
    }
}
