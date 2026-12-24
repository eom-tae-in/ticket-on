package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.admin.port.in.ResetPublicProfileUseCase;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.organizer.port.out.OrganizerLogoStoragePort;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.application.organizer.service.LogoFileCleanup;
import com.ticketon.domain.account.AccountErrorCode;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.account.Nickname;
import com.ticketon.domain.account.RandomNicknameGenerator;
import com.ticketon.domain.account.StaffAccount;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.notification.ContactPoint;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.organizer.Organizer;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import com.ticketon.domain.organizer.OrganizerLogo;
import java.time.Clock;
import java.util.random.RandomGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ResetPublicProfileService implements ResetPublicProfileUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final OrganizerLogoStoragePort logoStorage;
    private final StaffAccountRepository staffAccountRepository;
    private final RandomGenerator randomGenerator;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    ResetPublicProfileService(AdminAccountRepository adminAccountRepository, OrganizerRepository organizerRepository,
            OrganizerLogoStoragePort logoStorage, StaffAccountRepository staffAccountRepository, RandomGenerator randomGenerator,
            AdminOperationRecorder operationRecorder, SendNotificationUseCase sendNotificationUseCase, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.organizerRepository = organizerRepository;
        this.logoStorage = logoStorage;
        this.staffAccountRepository = staffAccountRepository;
        this.randomGenerator = randomGenerator;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void resetLogo(AccountRef admin, long organizerId) {
        AccountRef permitted = permitted(admin, AdminAction.RESET_ORGANIZER_LOGO);
        Organizer organizer = organizerRepository.findByIdForUpdate(organizerId)
                .orElseThrow(() -> new NotFoundException(OrganizerErrorCode.ORGANIZER_NOT_FOUND, "주최자 " + organizerId));
        OrganizerLogo removed = organizer.resetLogo()
                .orElseThrow(() -> new NotFoundException(OrganizerErrorCode.ORGANIZER_LOGO_NOT_FOUND, "주최자 " + organizerId));
        organizerRepository.savePublicProfile(organizer);
        LogoFileCleanup.deleteAfterCommit(logoStorage, removed);
        String name = organizer.name().value();
        operationRecorder.record(AdminOperationRecord.organizerLogoReset(permitted, organizerId, organizer.name(), clock.instant()));
        if (organizer.isActive()) {
            send(NotificationRecipient.organizer(organizerId), NotificationKind.ORGANIZER_LOGO_RESET, "'%s' 로고를 초기화했습니다".formatted(name), """
                    '%s'의 로고가 운영 정책에 맞지 않아 지웠습니다. 지금은 이름 첫 글자로 보입니다.
                    주최자 공개 정보에서 새 로고를 올리실 수 있습니다.
                    """.formatted(name));
        }
    }

    @Override
    @Transactional
    public void resetNickname(AccountRef admin, long staffAccountId) {
        AccountRef permitted = permitted(admin, AdminAction.RESET_STAFF_NICKNAME);
        StaffAccount account = lock(staffAccountId);
        String previous = account.nickname().value();
        Nickname random = RandomNicknameGenerator.pick(staffAccountRepository.takenNicknamesAmong(RandomNicknameGenerator.candidates()),
                randomGenerator);
        account.changeNickname(random, staffAccountRepository.nicknameAvailability(random));
        staffAccountRepository.saveProfile(account);
        operationRecorder.record(AdminOperationRecord.staffNicknameReset(permitted, staffAccountId, previous, random.value(), clock.instant()));
        notifyStaff(account, "닉네임을 초기화했습니다", """
                닉네임 '%s'이(가) 운영 정책에 맞지 않아 '%s'(으)로 바꿨습니다.
                내 프로필에서 다른 닉네임으로 바꾸실 수 있습니다.
                """.formatted(previous, random.value()));
    }

    @Override
    @Transactional
    public void resetIntroduction(AccountRef admin, long staffAccountId) {
        AccountRef permitted = permitted(admin, AdminAction.RESET_STAFF_INTRODUCTION);
        StaffAccount account = lock(staffAccountId);
        if (!account.changeIntroduction(null)) {
            throw new NotFoundException(AccountErrorCode.STAFF_INTRODUCTION_NOT_FOUND, "운영진 " + staffAccountId);
        }
        staffAccountRepository.saveProfile(account);
        operationRecorder.record(AdminOperationRecord.staffIntroductionReset(permitted, staffAccountId, account.nickname().value(), clock.instant()));
        notifyStaff(account, "한 줄 소개를 초기화했습니다", """
                한 줄 소개가 운영 정책에 맞지 않아 비웠습니다.
                내 프로필에서 새 소개를 적으실 수 있습니다.
                """);
    }

    private StaffAccount lock(long staffAccountId) {
        return staffAccountRepository.findByIdForUpdate(staffAccountId).filter(account -> !account.isWithdrawn())
                .orElseThrow(() -> new NotFoundException(AccountErrorCode.STAFF_NOT_FOUND, "운영진 " + staffAccountId));
    }

    private void notifyStaff(StaffAccount account, String title, String body) {
        send(NotificationRecipient.contact(ContactPoint.emailOnly(account.personalInformation().email())), NotificationKind.STAFF_PROFILE_RESET, title,
                body);
    }

    private void send(NotificationRecipient recipient, NotificationKind kind, String title, String body) {
        sendNotificationUseCase.send(new SendNotificationCommand(recipient, kind, new NotificationContent(title, body)));
    }

    private AccountRef permitted(AccountRef admin, AdminAction action) {
        AdminAccount account = ReviewingAdmin.of(adminAccountRepository, admin);
        account.requirePermission(action);
        return account.accountRef();
    }
}
