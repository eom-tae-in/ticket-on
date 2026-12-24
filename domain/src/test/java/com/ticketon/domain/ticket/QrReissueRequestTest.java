package com.ticketon.domain.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketon.domain.error.DomainException;
import com.ticketon.domain.organizer.RejectionReason;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** docs/07 "QR 재발행". 김서연이 R석 4열 5번과 6번의 링크를 회사 단톡방에 올렸다(docs/15). */
@DisplayName("QR 재발행 신청")
class QrReissueRequestTest {

    private static final Instant NOW = Instant.parse("2027-03-12T12:10:00Z");
    private static final LocalDate MARCH_12 = LocalDate.of(2027, 3, 12);

    @Test
    @DisplayName("관리자가 신청한 티켓 가운데 바꿀 것을 고르고, 한 번 처리하면 다시 처리하지 못한다")
    void reissueChosen() {
        QrReissueRequest request = leaked();

        request.reissue(Set.of(501L), NOW);

        assertThat(request.status()).isEqualTo(QrReissueStatus.REISSUED);
        assertThat(request.reissuedTicketIds()).containsExactly(501L);
        assertRejected(() -> request.reject(RejectionReason.of("확인 불가"), NOW), TicketErrorCode.QR_REISSUE_ALREADY_REVIEWED);
        assertRejected(() -> request.reissue(Set.of(502L), NOW), TicketErrorCode.QR_REISSUE_ALREADY_REVIEWED);
    }

    @Test
    @DisplayName("신청하지 않은 티켓은 바꾸지 못한다")
    void notRequestedTicket() {
        QrReissueRequest request = leaked();

        assertRejected(() -> request.reissue(Set.of(501L, 503L), NOW), TicketErrorCode.QR_REISSUE_CHOICE_OUTDATED);
        assertRejected(() -> request.reissue(Set.of(), NOW), TicketErrorCode.QR_REISSUE_CHOICE_OUTDATED);
        assertThat(request.status()).isEqualTo(QrReissueStatus.REQUESTED);
    }

    @Test
    @DisplayName("기타는 직접 적은 글을, 나머지는 고른 사유를 보인다")
    void reason() {
        assertThat(new QrReissueReason(QrReissueReasonKind.LEAKED, null).shown()).isEqualTo("티켓이 외부에 유출됨");
        assertThat(new QrReissueReason(QrReissueReasonKind.OTHER, " 화면을 찍혔어요 ").shown()).isEqualTo("화면을 찍혔어요");
        assertThatIllegalArgumentException().isThrownBy(() -> new QrReissueReason(QrReissueReasonKind.OTHER, " "));
        assertThatIllegalArgumentException().isThrownBy(() -> new QrReissueReason(QrReissueReasonKind.LEAKED, "글"));
    }

    @Test
    @DisplayName("기한은 다음 관람일이고 3일 전부터 임박이다. 지난 뒤에도 임박으로 남고, 관람일이 없으면 기한도 없다")
    void deadline() {
        LocalDate march15 = LocalDate.of(2027, 3, 15);

        QrReissueDeadline next = QrReissueDeadline.of(List.of(LocalDate.of(2027, 3, 11), march15, LocalDate.of(2027, 3, 16)), MARCH_12)
                .orElseThrow();
        assertThat(next.dueDate()).isEqualTo(march15);
        assertThat(next.isApproaching(MARCH_12)).isTrue();
        assertThat(next.isApproaching(MARCH_12.minusDays(1))).isFalse();
        assertThat(QrReissueDeadline.of(List.of(march15), LocalDate.of(2027, 3, 20)).orElseThrow().isApproaching(LocalDate.of(2027, 3, 20)))
                .isTrue();
        assertThat(QrReissueDeadline.of(List.of(), MARCH_12)).isEmpty();
    }

    private static QrReissueRequest leaked() {
        return QrReissueRequest.submit(1, 77, 9, List.of(501L, 502L), new QrReissueReason(QrReissueReasonKind.LEAKED, null), NOW);
    }

    private static void assertRejected(ThrowingCallable call, TicketErrorCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(DomainException.class, refused -> assertThat(refused.errorCode()).isEqualTo(code));
    }
}
