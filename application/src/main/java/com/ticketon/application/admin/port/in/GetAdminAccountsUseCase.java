package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminGrade;
import com.ticketon.domain.error.PermissionDeniedException;
import java.time.Instant;
import java.util.List;

/** 관리자 계정 보기. */
public interface GetAdminAccountsUseCase {

    /** 로그인한 관리자 자신. */
    AdminAccountResult getMine(AccountRef admin);

    /**
     * 발급한 관리자 계정 전부 — 발급한 순서.
     *
     * @throws PermissionDeniedException 최고 관리자가 아니면
     */
    List<AdminAccountResult> getAll(AccountRef admin);

    /**
     * @param email    로그인 아이디
     * @param grade    등급
     * @param issuedAt 발급한 일시
     */
    record AdminAccountResult(long adminAccountId, String email, AdminGrade grade, Instant issuedAt) {
    }
}
