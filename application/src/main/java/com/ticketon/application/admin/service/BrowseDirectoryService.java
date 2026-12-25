package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.BrowseDirectoryUseCase;
import com.ticketon.application.admin.port.in.OrganizerDossierResult;
import com.ticketon.application.admin.port.out.EventDirectoryQueryPort;
import com.ticketon.application.admin.port.out.OrganizerDirectoryQueryPort;
import com.ticketon.application.admin.port.out.StaffDirectoryQueryPort;
import com.ticketon.application.admin.query.EventDirectoryFilter;
import com.ticketon.application.admin.query.EventDirectoryPage;
import com.ticketon.application.admin.query.FoundStaff;
import com.ticketon.application.admin.query.OrganizerDirectoryFilter;
import com.ticketon.application.admin.query.OrganizerDirectoryPage;
import com.ticketon.application.admin.query.OrganizerDossier;
import com.ticketon.application.admin.query.OtherGenre;
import com.ticketon.application.organizer.port.out.OrganizerLogoStoragePort;
import com.ticketon.domain.account.AccountErrorCode;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.Nickname;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import com.ticketon.domain.policy.QuantityPolicy;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class BrowseDirectoryService implements BrowseDirectoryUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final OrganizerDirectoryQueryPort organizerQueryPort;
    private final EventDirectoryQueryPort eventQueryPort;
    private final StaffDirectoryQueryPort staffQueryPort;
    private final OrganizerLogoStoragePort logoStorage;

    BrowseDirectoryService(AdminAccountRepository adminAccountRepository, OrganizerDirectoryQueryPort organizerQueryPort,
            EventDirectoryQueryPort eventQueryPort, StaffDirectoryQueryPort staffQueryPort, OrganizerLogoStoragePort logoStorage) {
        this.adminAccountRepository = adminAccountRepository;
        this.organizerQueryPort = organizerQueryPort;
        this.eventQueryPort = eventQueryPort;
        this.staffQueryPort = staffQueryPort;
        this.logoStorage = logoStorage;
    }

    @Override
    public OrganizerDirectoryPage organizers(AccountRef admin, OrganizerDirectoryFilter filter, String keyword, int page) {
        ReviewingAdmin.of(adminAccountRepository, admin);
        return organizerQueryPort.find(filter, keywordOf(keyword), offsetOf(page), PAGE_SIZE);
    }

    @Override
    public OrganizerDossierResult organizer(AccountRef admin, long organizerId) {
        ReviewingAdmin.of(adminAccountRepository, admin);
        OrganizerDossier dossier = organizerQueryPort.findDossier(organizerId, QuantityPolicy.ADMIN_RECENT_STAFF_OPERATIONS)
                .orElseThrow(() -> new NotFoundException(OrganizerErrorCode.ORGANIZER_NOT_FOUND, "주최자 " + organizerId));
        return new OrganizerDossierResult(dossier, dossier.logo() == null ? null : logoStorage.publicUrlOf(dossier.logo()));
    }

    @Override
    public EventDirectoryPage events(AccountRef admin, EventDirectoryFilter filter, String keyword, int page) {
        ReviewingAdmin.of(adminAccountRepository, admin);
        return eventQueryPort.find(filter, keywordOf(keyword), offsetOf(page), PAGE_SIZE);
    }

    @Override
    public FoundStaff staff(AccountRef admin, String nicknameOrEmail) {
        ReviewingAdmin.of(adminAccountRepository, admin);
        String keyword = nicknameOrEmail.strip();
        Optional<FoundStaff> found = Optional.empty();
        if (EmailAddress.isValid(keyword)) {
            found = staffQueryPort.findByEmail(EmailAddress.of(keyword));
        } else if (Nickname.isValid(keyword)) {
            found = staffQueryPort.findByNickname(Nickname.of(keyword));
        }
        return found.orElseThrow(() -> new NotFoundException(AccountErrorCode.STAFF_NOT_FOUND, "운영진 찾기"));
    }

    @Override
    public List<OtherGenre> otherGenres(AccountRef admin) {
        ReviewingAdmin.of(adminAccountRepository, admin);
        return eventQueryPort.findOtherGenres();
    }

    private static String keywordOf(String keyword) {
        return keyword == null || keyword.isBlank() ? null : keyword.strip();
    }

    private static int offsetOf(int page) {
        return (page - 1) * PAGE_SIZE;
    }
}
