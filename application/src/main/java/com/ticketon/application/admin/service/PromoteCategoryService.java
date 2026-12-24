package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.PromoteCategoryUseCase;
import com.ticketon.application.event.port.out.EventCategoryRepository;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.event.EventCategory;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PromoteCategoryService implements PromoteCategoryUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final EventCategoryRepository categoryRepository;
    private final AdminOperationRecorder operationRecorder;
    private final Clock clock;

    PromoteCategoryService(AdminAccountRepository adminAccountRepository, EventCategoryRepository categoryRepository,
            AdminOperationRecorder operationRecorder, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.categoryRepository = categoryRepository;
        this.operationRecorder = operationRecorder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void promote(AccountRef admin, EventCategory category) {
        AdminAccount account = ReviewingAdmin.of(adminAccountRepository, admin);
        account.requirePermission(AdminAction.PROMOTE_EVENT_CATEGORY);
        categoryRepository.loadCatalog().requireNew(category);
        long categoryId = categoryRepository.add(category);
        operationRecorder.record(AdminOperationRecord.categoryPromoted(account.accountRef(), categoryId, category, clock.instant()));
    }
}
