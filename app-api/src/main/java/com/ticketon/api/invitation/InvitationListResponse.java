package com.ticketon.api.invitation;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.booking.TicketDisplayStatusCode;
import com.ticketon.application.invitation.port.in.InvitationListResult;
import com.ticketon.application.invitation.port.in.InvitationListResult.DirectNoticeLine;
import com.ticketon.application.invitation.port.in.InvitationListResult.InvitationLine;
import com.ticketon.application.invitation.port.in.InvitationListResult.TicketLine;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.PhoneNumber;
import com.ticketon.domain.notification.ContactPoint;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

/** 초대권 목록. */
@Schema(description = "초대권 목록")
public record InvitationListResponse(
        @Schema(description = "초대권 — 최근에 발권한 것부터. 회수한 것도 남는다", requiredMode = REQUIRED) List<InvitationResponse> invitations,
        @Schema(description = "직접 알려야 할 초대권 — 검색과 상관없이 전부", requiredMode = REQUIRED) List<DirectNoticeResponse> directNotices) {

    static InvitationListResponse from(InvitationListResult result) {
        return new InvitationListResponse(result.invitations().stream().map(InvitationResponse::from).toList(),
                result.directNotices().stream().map(DirectNoticeResponse::from).toList());
    }

    private static OffsetDateTime koreanTime(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    /** 초대권 하나. */
    @Schema(description = "목록의 초대권 하나")
    public record InvitationResponse(
            @Schema(description = "초대권 id", example = "55", requiredMode = REQUIRED) long invitationId,
            @Schema(description = "종류", requiredMode = REQUIRED) InvitationKindCode kind,
            @Schema(description = "받는 사람 / 용도", example = "○○기업", requiredMode = REQUIRED) String recipient,
            @Schema(description = "전달 수단", requiredMode = REQUIRED) InvitationDeliveryCode delivery,
            @Schema(description = "이메일. 적지 않았으면 없다", example = "press@example.com", nullable = true) String email,
            @Schema(description = "휴대폰 번호 — 숫자만. 적지 않았으면 없다", example = "01012345678", nullable = true) String phoneNumber,
            @Schema(description = "받는 사람의 링크", example = "https://ticketon.example/i/9fK2…", requiredMode = REQUIRED) String link,
            @Schema(description = "발권한 때", requiredMode = REQUIRED) OffsetDateTime issuedAt,
            @Schema(description = "회차 — 날짜 순", requiredMode = REQUIRED) List<InvitationSessionResponse> sessions,
            @Schema(description = "티켓 — 순번 순", requiredMode = REQUIRED) List<IssuedTicketResponse> tickets) {

        static InvitationResponse from(InvitationLine line) {
            return new InvitationResponse(line.invitationId(), InvitationKindCode.from(line.kind()), line.recipient(),
                    InvitationDeliveryCode.from(line.delivery()),
                    line.contact().flatMap(ContactPoint::email).map(EmailAddress::value).orElse(null),
                    line.contact().flatMap(ContactPoint::phoneNumber).map(PhoneNumber::digits).orElse(null), line.link(), koreanTime(line.issuedAt()),
                    line.sessions().stream().map(InvitationSessionResponse::from).toList(),
                    line.tickets().stream().map(IssuedTicketResponse::from).toList());
        }
    }

    /** 초대권의 티켓 하나. */
    @Schema(description = "목록의 초대권 티켓 하나")
    public record IssuedTicketResponse(
            @Schema(description = "티켓 id — 일부 회수에 쓴다", example = "9001", requiredMode = REQUIRED) long ticketId,
            @Schema(description = "자리", example = "R석 2열 1번", requiredMode = REQUIRED) String label,
            @Schema(description = "상태", requiredMode = REQUIRED) TicketDisplayStatusCode status,
            @Schema(description = "화면에 보일 상태", example = "회수됨", requiredMode = REQUIRED) String statusLabel,
            @Schema(description = "회수 · 취소된 때. 유효하면 없다", nullable = true) OffsetDateTime cancelledAt) {

        static IssuedTicketResponse from(TicketLine line) {
            return new IssuedTicketResponse(line.ticketId(), line.label(), TicketDisplayStatusCode.from(line.status()), line.statusLabel(),
                    line.cancelledAt().map(InvitationListResponse::koreanTime).orElse(null));
        }
    }

    /** 직접 알려야 할 초대권 하나. */
    @Schema(description = "링크만 복사해 보내 주최자가 직접 알려야 할 초대권 하나")
    public record DirectNoticeResponse(
            @Schema(description = "기록 id", example = "7", requiredMode = REQUIRED) long noticeId,
            @Schema(description = "받는 사람 / 용도", example = "○○기업", requiredMode = REQUIRED) String recipient,
            @Schema(description = "알릴 일", example = "3월 14일(일) 19:00 회차 취소", requiredMode = REQUIRED) String summary,
            @Schema(description = "생긴 때", requiredMode = REQUIRED) OffsetDateTime createdAt) {

        static DirectNoticeResponse from(DirectNoticeLine line) {
            return new DirectNoticeResponse(line.noticeId(), line.recipient(), line.summary(), koreanTime(line.createdAt()));
        }
    }
}
