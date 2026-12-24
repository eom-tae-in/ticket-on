package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.ManageBlockListUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 차단 목록 — 주최자 신청을 심사할 때 이름과 연락처를 대조한다. */
@RestController
@RequestMapping("/api/admin/block-list")
@Tag(name = "차단 목록", description = "영구 정지한 주최자와 차단한 사람 (docs/13 \"차단 목록\")")
public class BlockListController {

    private final ManageBlockListUseCase manageBlockListUseCase;

    public BlockListController(ManageBlockListUseCase manageBlockListUseCase) {
        this.manageBlockListUseCase = manageBlockListUseCase;
    }

    @Operation(summary = "차단 목록")
    @GetMapping
    public BlockListResponse get(@CurrentAccount AccountRef account) {
        return BlockListResponse.from(manageBlockListUseCase.get(account));
    }

    @Operation(summary = "사람 차단 해제", description = "잘못 차단한 운영진을 푼다. 최고 관리자만 한다. 없거나 이미 풀었으면 404 STAFF_BLOCK_NOT_FOUND.")
    @PostMapping("/staff/{blockId}/lift")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void liftStaffBlock(@CurrentAccount AccountRef account, @PathVariable @Positive(message = "형식이 올바르지 않습니다.") long blockId) {
        manageBlockListUseCase.liftStaffBlock(account, blockId);
    }
}
