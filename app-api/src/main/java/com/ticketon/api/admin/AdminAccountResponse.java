package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.account.AdminGradeCode;
import com.ticketon.application.admin.port.in.GetAdminAccountsUseCase.AdminAccountResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

/** 관리자 계정 하나({@link AdminAccountResult}). 관리자는 이름을 받지 않는다(docs/01 "관리자 계정에는 프로필이 없습니다"). */
@Schema(description = "관리자 계정")
public record AdminAccountResponse(
        @Schema(description = "관리자 계정 id", example = "1", requiredMode = REQUIRED)
        long adminAccountId,
        @Schema(description = "이메일 — 로그인 아이디", example = "admin@ticket-on.example", requiredMode = REQUIRED)
        String email,
        @Schema(description = "등급", requiredMode = REQUIRED)
        AdminGradeCode grade,
        @Schema(description = "발급한 일시 — 한국 시각(+09:00)", example = "2026-03-02T10:00:00+09:00", requiredMode = REQUIRED)
        OffsetDateTime issuedAt) {

    static AdminAccountResponse from(AdminAccountResult result) {
        return new AdminAccountResponse(result.adminAccountId(), result.email(), AdminGradeCode.from(result.grade()),
                result.issuedAt().atZone(KoreanTime.ZONE).toOffsetDateTime());
    }

    @Schema(description = "관리자 계정 목록")
    public record AdminAccountListResponse(
            @Schema(description = "발급한 순서", requiredMode = REQUIRED)
            List<AdminAccountResponse> accounts) {

        static AdminAccountListResponse from(List<AdminAccountResult> results) {
            return new AdminAccountListResponse(results.stream().map(AdminAccountResponse::from).toList());
        }
    }
}
