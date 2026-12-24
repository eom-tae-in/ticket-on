package com.ticketon.api.invitation;

import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.PhoneNumber;
import com.ticketon.domain.notification.ContactPoint;
import java.util.Optional;

/** 요청의 연락처 두 칸을 도메인 연락처로 바꾼다. 빈 칸은 적지 않은 것이다. */
final class InvitationContact {

    private InvitationContact() {
    }

    static Optional<ContactPoint> of(String email, String phoneNumber) {
        Optional<EmailAddress> filledEmail = filled(email).map(EmailAddress::of);
        Optional<PhoneNumber> filledPhoneNumber = filled(phoneNumber).map(PhoneNumber::of);
        return filledEmail.isEmpty() && filledPhoneNumber.isEmpty() ? Optional.empty()
                : Optional.of(new ContactPoint(filledEmail, filledPhoneNumber));
    }

    private static Optional<String> filled(String input) {
        return Optional.ofNullable(input).filter(text -> !text.isBlank());
    }
}
