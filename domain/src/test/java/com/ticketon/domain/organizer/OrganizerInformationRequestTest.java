package com.ticketon.domain.organizer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.ticketon.domain.error.RuleViolationException;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("비사업자 주최자 정보 제공 요청")
class OrganizerInformationRequestTest {

    private static final Instant REGISTERED = Instant.parse("2027-03-11T07:40:00Z");
    private static final Instant CLOSED = REGISTERED.plus(Duration.ofDays(1));

    @Test
    @DisplayName("제공하면 근거와 시각이 남고, 다시 처리하지 못한다")
    void provides() {
        OrganizerInformationRequest request = register(BusinessStatus.NON_BUSINESS, "2027-00000");

        request.provide(InformationProvisionGround.ORGANIZER_CONSENT, CLOSED);

        assertThat(request.ground()).contains(InformationProvisionGround.ORGANIZER_CONSENT);
        assertThat(request.closedAt()).contains(CLOSED);
        assertThatExceptionOfType(RuleViolationException.class).isThrownBy(() -> request.reject("근거가 없습니다.", CLOSED))
                .satisfies(thrown -> assertThat(thrown.errorCode()).isEqualTo(OrganizerErrorCode.INFORMATION_REQUEST_ALREADY_CLOSED));
    }

    @Test
    @DisplayName("거절하면 까닭이 남는다")
    void rejects() {
        OrganizerInformationRequest request = register(BusinessStatus.NON_BUSINESS, " ");

        request.reject(" 공문이 없습니다. ", CLOSED);

        assertThat(request.rejectionReason()).contains("공문이 없습니다.");
        assertThat(request.caseNumber()).isEmpty();
        assertThat(request.source()).isEqualTo("전자거래분쟁조정위원회");
    }

    @Test
    @DisplayName("사업자는 정보가 이미 공개돼 있어 등록하지 못한다")
    void businessIsAlreadyPublic() {
        assertThatExceptionOfType(RuleViolationException.class).isThrownBy(() -> register(BusinessStatus.BUSINESS, null))
                .satisfies(thrown -> assertThat(thrown.errorCode()).isEqualTo(OrganizerErrorCode.ORGANIZER_INFORMATION_ALREADY_PUBLIC));
    }

    @Test
    @DisplayName("요청한 곳은 비울 수 없다")
    void requesterIsRequired() {
        assertThatIllegalArgumentException().isThrownBy(() -> OrganizerInformationRequest.register(1, BusinessStatus.NON_BUSINESS, 2, " ", null,
                REGISTERED));
    }

    private static OrganizerInformationRequest register(BusinessStatus status, String caseNumber) {
        return OrganizerInformationRequest.register(1, status, 2, "전자거래분쟁조정위원회", caseNumber, REGISTERED);
    }
}
