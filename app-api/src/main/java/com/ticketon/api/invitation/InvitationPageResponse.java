package com.ticketon.api.invitation;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.booking.SharedTicketResponse.InvalidResponse;
import com.ticketon.api.booking.TicketDisplayStatusCode;
import com.ticketon.application.invitation.port.in.InvitationPageResult;
import com.ticketon.application.invitation.port.in.InvitationPageResult.TicketLine;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 초대권 링크 페이지. 열 수 있으면 invitation이, 열 수 없으면 invalid가 있다.
 *
 * @param invitation 초대권
 * @param invalid    열 수 없는 까닭
 */
@Schema(description = "초대권 링크 페이지. 열 수 있으면 invitation이, 열 수 없으면 invalid가 있다")
public record InvitationPageResponse(
        @Schema(description = "초대권", nullable = true) OpenedInvitationResponse invitation,
        @Schema(description = "열 수 없는 까닭", nullable = true) InvalidResponse invalid) {

    static InvitationPageResponse from(InvitationPageResult result) {
        return switch (result) {
            case InvitationPageResult.Opened opened -> new InvitationPageResponse(OpenedInvitationResponse.from(opened), null);
            case InvitationPageResult.Invalid invalid -> new InvitationPageResponse(null, InvalidResponse.from(invalid.reason()));
        };
    }

    /** 열린 초대권. */
    @Schema(description = "열린 초대권")
    public record OpenedInvitationResponse(
            @Schema(description = "종류 — 개별이면 그 한 장만 있다", requiredMode = REQUIRED) InvitationKindCode kind,
            @Schema(description = "받는 사람 / 용도", example = "○○기업", requiredMode = REQUIRED) String recipient,
            @Schema(description = "행사 이름", example = "봄밤의 낭독극", requiredMode = REQUIRED) String eventTitle,
            @Schema(description = "장소 이름", example = "대학로 소극장 늘봄", requiredMode = REQUIRED) String venueName,
            @Schema(description = "회차 — 날짜 순", requiredMode = REQUIRED) List<InvitationSessionResponse> sessions,
            @Schema(description = "티켓 — 순번 순. 회수 · 취소된 줄도 있다", requiredMode = REQUIRED) List<InvitationTicketResponse> tickets) {

        static OpenedInvitationResponse from(InvitationPageResult.Opened opened) {
            return new OpenedInvitationResponse(InvitationKindCode.from(opened.kind()), opened.recipient(), opened.eventTitle(), opened.venueName(),
                    opened.sessions().stream().map(InvitationSessionResponse::from).toList(),
                    opened.tickets().stream().map(InvitationTicketResponse::from).toList());
        }
    }

    /** 티켓 한 줄. */
    @Schema(description = "초대권 링크 페이지의 티켓 한 줄")
    public record InvitationTicketResponse(
            @Schema(description = "자리. 수량형이면 티켓 번호", example = "1층 2열 1번", requiredMode = REQUIRED) String place,
            @Schema(description = "구역 이름", example = "R석", requiredMode = REQUIRED) String zoneName,
            @Schema(description = "짧은 티켓 번호", example = "0091-1", requiredMode = REQUIRED) String number,
            @Schema(description = "상태", requiredMode = REQUIRED) TicketDisplayStatusCode status,
            @Schema(description = "화면에 보일 상태", example = "회수됨", requiredMode = REQUIRED) String statusLabel,
            @Schema(description = "입장한 회차의 id. 묶음권은 날마다 다르다", requiredMode = REQUIRED) List<Long> enteredSessionIds,
            @Schema(description = "QR 열쇠이자 한 장 공유 링크(/t/)의 열쇠. QR을 그리지 않는 티켓이면 없다", nullable = true) String qrKey) {

        static InvitationTicketResponse from(TicketLine line) {
            return new InvitationTicketResponse(line.place(), line.zoneName(), line.number(), TicketDisplayStatusCode.from(line.status()),
                    line.statusLabel(), line.enteredSessionIds().stream().sorted().toList(), line.qrKey().orElse(null));
        }
    }
}
