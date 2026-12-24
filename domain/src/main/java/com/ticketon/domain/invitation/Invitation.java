package com.ticketon.domain.invitation;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.SessionTimes;
import com.ticketon.domain.notification.ContactPoint;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.ShareLinkInvalidReason;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParentNumber;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * 초대권 — 주최자가 결제 없이 발권하는 묶음. 예매 건처럼 티켓 N장의 부모다(docs/14 "티켓의 부모 — 예매 건과 초대권").
 * <p>
 * <b>받는 사람 하나에 초대권 하나, 링크 하나다.</b> 세 사람을 개별로 초대하면 초대권 셋이고 저마다 티켓 한 장을 갖는다. 단체 초대는 초대권 하나에
 * 티켓이 여러 장이다(docs/09 "이름이 붙는 단위와 링크가 나가는 단위"). 회수됐는지는 따로 적지 않는다 — 티켓이 모두 회수됐으면 회수된 초대권이다.
 * <p>
 * 돈이 오가지 않는다: 매수 제한에 들지 않고, 변경 · 환불이 없고 회수만 있다(docs/09 "발권 후"). 회차 · 구역 · 좌석은 티켓이 갖는다.
 */
public final class Invitation {

    private final Long id;
    private final long eventId;
    private final InvitationNumber number;
    private final InvitationKind kind;
    private final InvitationRecipient recipient;
    private InvitationDelivery delivery;
    private ContactPoint contact;
    private final InvitationLinkKey linkKey;
    private final Instant issuedAt;

    private Invitation(Long id, long eventId, InvitationNumber number, InvitationKind kind, InvitationRecipient recipient,
            InvitationDelivery delivery, ContactPoint contact, InvitationLinkKey linkKey, Instant issuedAt) {
        this.id = id;
        this.eventId = eventId;
        this.number = Objects.requireNonNull(number, "number");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.recipient = Objects.requireNonNull(recipient, "recipient");
        this.delivery = Objects.requireNonNull(delivery, "delivery");
        this.contact = contact;
        this.linkKey = Objects.requireNonNull(linkKey, "linkKey");
        this.issuedAt = Objects.requireNonNull(issuedAt, "issuedAt");
    }

    /**
     * 새 초대권 — 아직 티켓이 없다. 저장해 id를 받은 뒤 {@link #issueTickets}로 티켓을 만든다.
     *
     * @param contact 받는 사람의 연락처. 적지 않았으면 비어 있다 — 적으면 현장 수동 검색에도 걸린다
     * @throws RuleViolationException 문자 · 이메일을 골랐는데 그 연락처가 없으면({@link InvitationErrorCode#CONTACT_REQUIRED_FOR_DELIVERY})
     */
    public static Invitation issue(long eventId, InvitationNumber number, InvitationKind kind, InvitationRecipient recipient,
            InvitationDelivery delivery, Optional<ContactPoint> contact, InvitationLinkKey linkKey, Instant now) {
        requireReachable(delivery, contact);
        return new Invitation(null, eventId, number, kind, recipient, delivery, contact.orElse(null), linkKey, now);
    }

    /** 저장소에서 읽은 값으로 되살린다. */
    public static Invitation restore(long id, long eventId, InvitationNumber number, InvitationKind kind, InvitationRecipient recipient,
            InvitationDelivery delivery, Optional<ContactPoint> contact, InvitationLinkKey linkKey, Instant issuedAt) {
        return new Invitation(id, eventId, number, kind, recipient, delivery, contact.orElse(null), linkKey, issuedAt);
    }

    /**
     * 자리마다 티켓 한 장을 만든다. 여러 날을 초대해도 사람마다 한 장이다 — 10명을 사흘 초대하면 30장이 아니라 10장(docs/09 "묶음권 초대").
     *
     * @param places     자리. 개별 초대는 하나다
     * @param sessionIds 날짜 순서의 회차
     * @param qrKeys     추측할 수 없는 QR 열쇠를 하나씩 내는 곳
     * @throws RuleViolationException 좌석이 있는데 회차가 둘 이상이면({@link InvitationErrorCode#SEATS_NEED_SINGLE_SESSION})
     */
    public List<Ticket> issueTickets(List<InvitedPlace> places, List<Long> sessionIds, Supplier<QrKey> qrKeys) {
        if (places.isEmpty() || (kind == InvitationKind.INDIVIDUAL && places.size() > 1)) {
            throw new IllegalArgumentException(kind + " 초대권의 장수가 맞지 않습니다: " + places.size());
        }
        if (sessionIds.size() > 1 && places.stream().anyMatch(place -> place.seatId().isPresent())) {
            throw new RuleViolationException(InvitationErrorCode.SEATS_NEED_SINGLE_SESSION, "행사 " + eventId + ", 회차 " + sessionIds);
        }
        long invitationId = id().orElseThrow(() -> new IllegalStateException("저장 전 초대권에는 티켓을 만들지 않습니다"));
        List<Ticket> tickets = new ArrayList<>();
        for (InvitedPlace place : places) {
            tickets.add(Ticket.issueForInvitation(invitationId, TicketParentNumber.of(number.value()), tickets.size() + 1, place.zoneId(),
                    place.seatId(), sessionIds, qrKeys.get()));
        }
        return tickets;
    }

    /**
     * 고른 티켓을 회수한다 — 티켓에 취소 사유 "초대권 회수"가 남는다.
     *
     * @throws RuleViolationException 회수할 티켓이 하나도 없으면({@link InvitationErrorCode#INVITATION_ALREADY_RECALLED}), 고른 티켓 중 이미
     *                                회수했거나 취소된 것이 있으면({@code TICKET_ALREADY_CANCELLED})
     */
    public void recall(List<Ticket> tickets, Instant now) {
        if (tickets.isEmpty()) {
            throw new RuleViolationException(InvitationErrorCode.INVITATION_ALREADY_RECALLED, "초대권 " + id);
        }
        tickets.forEach(ticket -> ticket.cancel(TicketCancellationReason.INVITATION_RECALLED, now));
    }

    /**
     * 링크를 다시 보낼 수단을 정한다. 앞으로 회차가 바뀔 때의 알림도 이 수단으로 간다.
     *
     * @param newContact 새로 적은 연락처. 비어 있으면 적어 둔 연락처를 쓴다
     * @throws RuleViolationException 그 수단의 연락처가 없으면({@link InvitationErrorCode#CONTACT_REQUIRED_FOR_DELIVERY})
     */
    public void deliverBy(InvitationDelivery newDelivery, Optional<ContactPoint> newContact) {
        Optional<ContactPoint> reached = newContact.or(this::contact);
        requireReachable(newDelivery, reached);
        delivery = newDelivery;
        contact = reached.orElse(null);
    }

    /**
     * 링크 페이지를 열 수 없는 까닭 — 열 수 있으면 비어 있다.
     * <ul>
     *   <li>티켓을 모두 회수했으면 <b>회수된 초대권</b>이다. 일부만 회수했으면 페이지에 회색 "회수됨"으로 남는다(docs/09 "발권 후").</li>
     *   <li>남은 티켓이 있는데 행사나 그 회차가 모두 끝났으면 <b>종료된 행사</b>다 — 티켓 한 장의 공유 링크와 같다(docs/07 "공유 링크의 수명").</li>
     *   <li>회차 취소 등으로 모두 취소됐으면 페이지는 열린다. 왜 취소됐는지 줄마다 보인다(docs/09 "회차가 취소되거나 바뀌면").</li>
     * </ul>
     *
     * @param tickets      이 초대권의 티켓 전부 — 회수 · 취소된 것도
     * @param sessionTimes 가리키는 회차마다 그 회차의 시각
     */
    public Optional<ShareLinkInvalidReason> linkInvalidReason(List<Ticket> tickets, EventStatus eventStatus, Map<Long, SessionTimes> sessionTimes,
            Instant now) {
        if (tickets.stream().allMatch(Invitation::isRecalled)) {
            return Optional.of(ShareLinkInvalidReason.RECALLED);
        }
        List<Ticket> liveTickets = tickets.stream().filter(ticket -> !ticket.isCancelled()).toList();
        boolean ended = eventStatus.isFinished() || liveTickets.stream().allMatch(ticket -> ticket.hasAllSessionsEnded(sessionTimes, now));
        return liveTickets.isEmpty() || !ended ? Optional.empty() : Optional.of(ShareLinkInvalidReason.EVENT_ENDED);
    }

    private static boolean isRecalled(Ticket ticket) {
        return ticket.cancellation().filter(cancellation -> cancellation.reason() == TicketCancellationReason.INVITATION_RECALLED).isPresent();
    }

    /** 고른 수단으로만 닿는 연락처 — 이메일과 전화번호를 다 적었어도 고른 쪽으로만 보낸다. 링크 복사면 비어 있다. */
    public Optional<ContactPoint> deliveryContact() {
        return switch (delivery) {
            case COPY_LINK -> Optional.empty();
            case SMS -> contact().flatMap(ContactPoint::phoneNumber).map(ContactPoint::phoneNumberOnly);
            case EMAIL -> contact().flatMap(ContactPoint::email).map(ContactPoint::emailOnly);
        };
    }

    private static void requireReachable(InvitationDelivery delivery, Optional<ContactPoint> contact) {
        if (!delivery.canReach(contact)) {
            throw new RuleViolationException(InvitationErrorCode.CONTACT_REQUIRED_FOR_DELIVERY, "전달 수단 " + delivery);
        }
    }

    /** 저장된 id. 저장 전이면 비어 있다. */
    public Optional<Long> id() {
        return Optional.ofNullable(id);
    }

    public long eventId() {
        return eventId;
    }

    public InvitationNumber number() {
        return number;
    }

    public InvitationKind kind() {
        return kind;
    }

    public InvitationRecipient recipient() {
        return recipient;
    }

    public InvitationDelivery delivery() {
        return delivery;
    }

    public Optional<ContactPoint> contact() {
        return Optional.ofNullable(contact);
    }

    public InvitationLinkKey linkKey() {
        return linkKey;
    }

    public Instant issuedAt() {
        return issuedAt;
    }
}
