package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.GetAdminAccountsUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class GetAdminAccountsService implements GetAdminAccountsUseCase {

    private final AdminAccountRepository adminAccountRepository;

    GetAdminAccountsService(AdminAccountRepository adminAccountRepository) {
        this.adminAccountRepository = adminAccountRepository;
    }

    @Override
    public AdminAccountResult getMine(AccountRef admin) {
        return resultOf(ReviewingAdmin.of(adminAccountRepository, admin));
    }

    @Override
    public List<AdminAccountResult> getAll(AccountRef admin) {
        ReviewingAdmin.of(adminAccountRepository, admin).requirePermission(AdminAction.ISSUE_ADMIN_ACCOUNT);
        return adminAccountRepository.findAll().stream().map(GetAdminAccountsService::resultOf).toList();
    }

    private static AdminAccountResult resultOf(AdminAccount account) {
        return new AdminAccountResult(account.id().orElseThrow(), account.email().value(), account.grade(), account.issuedAt());
    }
}
