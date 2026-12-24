package com.ticketon.application.invitation.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.invitation.InvitationDelivery;
import com.ticketon.domain.invitation.InvitationKind;
import com.ticketon.domain.invitation.InvitationRecipient;
import com.ticketon.domain.notification.ContactPoint;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

/**
 * 초대권 발권 입력.
 *
 * @param actingStaff    발권하는 운영진과 주최자
 * @param eventId        행사 id
 * @param kind           개별 / 단체
 * @param sessionIds     초대할 회차. 둘 이상이면 묶음권 초대 — 수량형만 된다
 * @param quantityZoneId 수량형으로 초대하면 그 구역. 지정석이면 비어 있다
 * @param guests         받는 사람. 단체면 하나, 개별이면 한 사람에 한 장씩
 * @param delivery       전달 수단
 * @param confirmed      판매 대기에서 띄우는 확인 창에 동의했는지
 */
public record IssueInvitationsCommand(ActingStaff actingStaff, long eventId, InvitationKind kind, Set<Long> sessionIds,
        OptionalLong quantityZoneId, List<Guest> guests, InvitationDelivery delivery, boolean confirmed) {

    /** 한 번에 발권하는 가장 많은 장수. */
    public static final int MAX_TICKETS = 200;

    public IssueInvitationsCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(quantityZoneId, "quantityZoneId");
        Objects.requireNonNull(delivery, "delivery");
        sessionIds = Set.copyOf(sessionIds);
        guests = List.copyOf(guests);
    }

    /** 발권할 장수. */
    public int ticketCount() {
        return guests.stream().mapToInt(Guest::ticketCount).sum();
    }

    /** 고른 좌석 전부. 수량형이면 비어 있다. */
    public List<Long> seatIds() {
        return guests.stream().flatMap(guest -> guest.seatIds().stream()).toList();
    }

    /**
     * 받는 사람 하나.
     *
     * @param recipient 받는 사람 / 용도
     * @param contact   연락처. 적지 않았으면 비어 있다
     * @param seatIds   지정석이면 고른 좌석. 수량형이면 비어 있다
     * @param headcount 수량형이면 사람 수. 지정석이면 0
     */
    public record Guest(InvitationRecipient recipient, Optional<ContactPoint> contact, List<Long> seatIds, int headcount) {

        public Guest {
            Objects.requireNonNull(recipient, "recipient");
            Objects.requireNonNull(contact, "contact");
            seatIds = List.copyOf(seatIds);
        }

        int ticketCount() {
            return seatIds.isEmpty() ? headcount : seatIds.size();
        }
    }
}
