package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.admin.port.in.AdminBookingResult;
import com.ticketon.application.admin.port.in.CancelBookingOnBehalfUseCase;
import com.ticketon.application.admin.port.in.CancellationInquiryReviewResult;
import com.ticketon.application.admin.port.in.FoundBookingsResult;
import com.ticketon.application.admin.port.out.BookingSearchPort;
import com.ticketon.application.admin.query.FoundBooking;
import com.ticketon.application.booking.port.in.BookingForAdminResult;
import com.ticketon.application.booking.port.in.CancelTicketsCommand;
import com.ticketon.application.booking.port.in.ManageBookingByAdminUseCase;
import com.ticketon.application.booking.port.in.ManageBookingByAdminUseCase.Cancelled;
import com.ticketon.application.booking.port.out.CancellationInquiryRepository;
import com.ticketon.application.booking.service.RefundSender;
import com.ticketon.application.eventchange.service.AfterCommitExecution;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.CancellationInquiry;
import com.ticketon.domain.booking.CancellationInquiryStatus;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.pricing.Money;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 문의와 예매 건의 처리, 조작 기록이 한 트랜잭션이고, 결제 업체에는 커밋한 뒤 환불을 요청한다. */
@Service
public class CancelBookingOnBehalfService implements CancelBookingOnBehalfUseCase {

    private static final int SEARCH_LIMIT = 50;

    /** 관객의 화면과 메일에는 예매번호의 끝 네 자리만 보인다. */
    private static final Pattern NUMBER_ENDING = Pattern.compile("[0-9]{4,12}");

    private final AdminAccountRepository adminAccountRepository;
    private final BookingSearchPort bookingSearchPort;
    private final ManageBookingByAdminUseCase manageBookingByAdminUseCase;
    private final CancellationInquiryRepository inquiryRepository;
    private final AudienceAccountRepository audienceAccountRepository;
    private final AdminOperationRecorder operationRecorder;
    private final AfterCommitExecution afterCommitExecution;
    private final RefundSender refundSender;
    private final Clock clock;

    CancelBookingOnBehalfService(AdminAccountRepository adminAccountRepository, BookingSearchPort bookingSearchPort,
            ManageBookingByAdminUseCase manageBookingByAdminUseCase, CancellationInquiryRepository inquiryRepository,
            AudienceAccountRepository audienceAccountRepository, AdminOperationRecorder operationRecorder,
            AfterCommitExecution afterCommitExecution, RefundSender refundSender, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.bookingSearchPort = bookingSearchPort;
        this.manageBookingByAdminUseCase = manageBookingByAdminUseCase;
        this.inquiryRepository = inquiryRepository;
        this.audienceAccountRepository = audienceAccountRepository;
        this.operationRecorder = operationRecorder;
        this.afterCommitExecution = afterCommitExecution;
        this.refundSender = refundSender;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public FoundBookingsResult search(AccountRef admin, String bookingNumberOrEmail) {
        permitted(admin);
        String keyword = bookingNumberOrEmail.strip();
        String digits = keyword.replaceAll("[.\\s-]", "");
        List<FoundBooking> found = List.of();
        if (NUMBER_ENDING.matcher(digits).matches()) {
            found = bookingSearchPort.findByNumberEndingWith(digits, SEARCH_LIMIT + 1);
        } else if (EmailAddress.isValid(keyword)) {
            found = bookingSearchPort.findByAudienceEmail(EmailAddress.of(keyword), SEARCH_LIMIT + 1);
        }
        return new FoundBookingsResult(found.stream().limit(SEARCH_LIMIT).toList(), found.size() > SEARCH_LIMIT);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AdminBookingResult getBooking(AccountRef admin, long bookingId) {
        permitted(admin);
        BookingForAdminResult booking = manageBookingByAdminUseCase.read(bookingId);
        return new AdminBookingResult(booking, emailOf(booking), inquiryRepository.findWaitingByBooking(bookingId));
    }

    @Override
    @Transactional
    public long register(AccountRef admin, long bookingId, Instant inquiredAt, String errorDescription) {
        AccountRef permitted = permitted(admin);
        BookingForAdminResult booking = manageBookingByAdminUseCase.read(bookingId);
        CancellationInquiry inquiry = inquiryRepository.add(
                CancellationInquiry.register(bookingId, inquiredAt, errorDescription, booking.bookedAt(), clock.instant()));
        operationRecorder.record(AdminOperationRecord.cancellationInquiryRegistered(permitted, inquiry, booking.bookingNumber()));
        return inquiry.id().orElseThrow();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CancellationInquiryReviewResult review(AccountRef admin, long inquiryId) {
        permitted(admin);
        CancellationInquiry inquiry = inquiryRepository.findById(inquiryId).orElseThrow(() -> notFound(inquiryId));
        BookingForAdminResult booking = manageBookingByAdminUseCase.read(inquiry.bookingId());
        return new CancellationInquiryReviewResult(inquiry, booking, emailOf(booking), inquiry.status() == CancellationInquiryStatus.WAITING
                ? manageBookingByAdminUseCase.choices(inquiry.bookingId(), inquiry.inquiredAt()) : List.of());
    }

    @Override
    @Transactional
    public void cancel(AccountRef admin, long inquiryId, List<CancelTicketsCommand.Choice> choices, long expectedReturnAmount) {
        AccountRef permitted = permitted(admin);
        CancellationInquiry inquiry = lock(inquiryId);
        Instant now = clock.instant();
        inquiry.complete(now);
        inquiryRepository.update(inquiry);
        String bookingNumber = manageBookingByAdminUseCase.read(inquiry.bookingId()).bookingNumber();
        Cancelled cancelled = manageBookingByAdminUseCase.cancel(inquiry.bookingId(), choices, expectedReturnAmount, inquiry.inquiredAt());
        operationRecorder.record(AdminOperationRecord.bookingCancelledOnBehalf(permitted, inquiry, bookingNumber, cancelled.tickets(),
                Money.of(cancelled.returnedAmount()), now));
        String task = "대신 취소 환불 · 문의 " + inquiryId;
        afterCommitExecution.run(task, () -> AfterCommitExecution.forEach(task, cancelled.refunds(), refundSender::send));
    }

    @Override
    @Transactional
    public void reject(AccountRef admin, long inquiryId, String reason) {
        AccountRef permitted = permitted(admin);
        CancellationInquiry inquiry = lock(inquiryId);
        Instant now = clock.instant();
        inquiry.reject(reason, now);
        inquiryRepository.update(inquiry);
        operationRecorder.record(AdminOperationRecord.cancellationInquiryRejected(permitted, inquiry,
                manageBookingByAdminUseCase.read(inquiry.bookingId()).bookingNumber(), now));
    }

    private CancellationInquiry lock(long inquiryId) {
        return inquiryRepository.findByIdForUpdate(inquiryId).orElseThrow(() -> notFound(inquiryId));
    }

    /** 탈퇴했으면 null이다. */
    private String emailOf(BookingForAdminResult booking) {
        return audienceAccountRepository.findById(booking.audienceAccountId())
                .filter(account -> account.status() != AudienceAccountStatus.WITHDRAWN)
                .map(account -> account.personalInformation().email().value()).orElse(null);
    }

    private static NotFoundException notFound(long inquiryId) {
        return new NotFoundException(BookingErrorCode.CANCELLATION_INQUIRY_NOT_FOUND, "문의 " + inquiryId);
    }

    private AccountRef permitted(AccountRef admin) {
        AdminAccount account = ReviewingAdmin.of(adminAccountRepository, admin);
        account.requirePermission(AdminAction.CANCEL_BOOKING_ON_BEHALF);
        return account.accountRef();
    }
}
