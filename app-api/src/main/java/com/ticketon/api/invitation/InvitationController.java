package com.ticketon.api.invitation;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.invitation.port.in.ConfirmDirectNoticeCommand;
import com.ticketon.application.invitation.port.in.ConfirmDirectNoticeUseCase;
import com.ticketon.application.invitation.port.in.GetInvitablePlacesQuery;
import com.ticketon.application.invitation.port.in.GetInvitablePlacesUseCase;
import com.ticketon.application.invitation.port.in.GetInvitationsQuery;
import com.ticketon.application.invitation.port.in.GetInvitationsUseCase;
import com.ticketon.application.invitation.port.in.IssueInvitationsCommand;
import com.ticketon.application.invitation.port.in.IssueInvitationsUseCase;
import com.ticketon.application.invitation.port.in.RecallInvitationUseCase;
import com.ticketon.application.invitation.port.in.RecommendInvitationSeatsQuery;
import com.ticketon.application.invitation.port.in.RecommendInvitationSeatsUseCase;
import com.ticketon.application.invitation.port.in.ResendInvitationUseCase;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.OptionalLong;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 초대권 발권 · 회수 · 다시 보내기(docs/09). 주최 관리 경로 규약을 따른다. 운영진 누구나 한다. */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}/invitations")
@Tag(name = "초대권", description = "결제 없이 자리를 마련해 보내는 초대권 — 운영진 누구나 (docs/09)")
public class InvitationController {

    static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REJECTIONS = "그 주최자에 지금 소속된 운영진이 아니면(없는 주최자 · 승인 전인 주최자도) 403 NOT_ORGANIZER_STAFF, "
            + "활동 중인 주최자가 아니면 403 ORGANIZER_NOT_ACTIVE. 없거나 지운 행사, 다른 주최자의 행사면 404 EVENT_NOT_FOUND.";

    private static final String INVITATION_REJECTIONS = "없거나 다른 행사의 초대권이면 404 INVITATION_NOT_FOUND, 모두 회수했으면 409 "
            + "INVITATION_ALREADY_RECALLED. " + REJECTIONS;

    private final IssueInvitationsUseCase issueInvitationsUseCase;
    private final RecallInvitationUseCase recallInvitationUseCase;
    private final ResendInvitationUseCase resendInvitationUseCase;
    private final GetInvitablePlacesUseCase getInvitablePlacesUseCase;
    private final RecommendInvitationSeatsUseCase recommendInvitationSeatsUseCase;
    private final GetInvitationsUseCase getInvitationsUseCase;
    private final ConfirmDirectNoticeUseCase confirmDirectNoticeUseCase;

    public InvitationController(IssueInvitationsUseCase issueInvitationsUseCase, RecallInvitationUseCase recallInvitationUseCase,
            ResendInvitationUseCase resendInvitationUseCase, GetInvitablePlacesUseCase getInvitablePlacesUseCase,
            RecommendInvitationSeatsUseCase recommendInvitationSeatsUseCase, GetInvitationsUseCase getInvitationsUseCase,
            ConfirmDirectNoticeUseCase confirmDirectNoticeUseCase) {
        this.issueInvitationsUseCase = issueInvitationsUseCase;
        this.recallInvitationUseCase = recallInvitationUseCase;
        this.resendInvitationUseCase = resendInvitationUseCase;
        this.getInvitablePlacesUseCase = getInvitablePlacesUseCase;
        this.recommendInvitationSeatsUseCase = recommendInvitationSeatsUseCase;
        this.getInvitationsUseCase = getInvitationsUseCase;
        this.confirmDirectNoticeUseCase = confirmDirectNoticeUseCase;
    }

    @Operation(summary = "초대권 목록", description = "최근에 발권한 것부터. 회수한 초대권도 남는다. 직접 알려야 할 초대권(링크만 복사해 보냈는데 회차가 "
            + "취소되거나 바뀐 것)을 함께 준다. " + REJECTIONS)
    @GetMapping
    public InvitationListResponse list(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @Parameter(description = "받는 사람 / 용도에서 찾을 글. 비우면 전부") @RequestParam(defaultValue = "") String keyword) {
        return InvitationListResponse.from(getInvitationsUseCase.get(new GetInvitationsQuery(actingStaff, eventId, keyword)));
    }

    @Operation(summary = "직접 알렸다고 하기", description = "직접 알려야 할 초대권을 목록에서 뺀다. 이미 뺐으면 그대로다. 없거나 다른 행사의 기록이면 404 "
            + "DIRECT_NOTICE_NOT_FOUND. " + REJECTIONS + " 운영진 조작 기록에 남는다.")
    @PostMapping("/direct-notices/{noticeId}/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmDirectNotice(@CurrentStaff ActingStaff actingStaff, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long noticeId) {
        confirmDirectNoticeUseCase.confirm(new ConfirmDirectNoticeCommand(actingStaff, eventId, noticeId));
    }

    @Operation(summary = "초대에 쓸 수 있는 자리", description = "고른 회차에 지금 초대할 수 있는 좌석과 수량형 구역의 사람 수. 그 회차의 예매가 마감되기 "
            + "전에는 관계자석만, 마감된 뒤에는 안 팔린 일반 자리도다. 끝났거나 취소된 회차면 409 SESSION_NOT_INVITABLE, 같은 날 두 회차면 409 "
            + "ONE_SESSION_PER_DATE. " + REJECTIONS)
    @GetMapping("/places")
    public InvitablePlacesResponse places(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @RequestParam @NotEmpty(message = "회차를 골라 주세요.") List<@Positive(message = INVALID_ID_MESSAGE) Long> sessionIds) {
        return InvitablePlacesResponse.from(
                getInvitablePlacesUseCase.get(new GetInvitablePlacesQuery(actingStaff, eventId, new LinkedHashSet<>(sessionIds))));
    }

    @Operation(summary = "연석 추천", description = "붙어 앉을 자리를 찾는다 — 같은 열에 이어진 자리, 없으면 앞뒤 두 열. 통로(블록 경계와 같은 열의 꺼진 "
            + "좌석)는 건너지 않는다. 없으면 빈 목록이다. 좌석을 잡아 두지는 않는다. 끝났거나 취소된 회차면 409 SESSION_NOT_INVITABLE. " + REJECTIONS)
    @GetMapping("/recommended-seats")
    public RecommendedSeatsResponse recommendSeats(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @RequestParam @Positive(message = INVALID_ID_MESSAGE) long sessionId,
            @RequestParam(required = false) @Positive(message = INVALID_ID_MESSAGE) Long zoneId,
            @RequestParam @Positive(message = "사람 수는 1 이상이어야 합니다.") @Max(value = IssueInvitationsCommand.MAX_TICKETS,
                    message = "한 번에 " + IssueInvitationsCommand.MAX_TICKETS + "장까지 발권할 수 있습니다.") int count) {
        return RecommendedSeatsResponse.from(recommendInvitationSeatsUseCase.recommend(new RecommendInvitationSeatsQuery(actingStaff, eventId,
                sessionId, zoneId == null ? OptionalLong.empty() : OptionalLong.of(zoneId), count)));
    }

    @Operation(summary = "초대권 발권", description = "자리를 잡고 티켓을 만든 뒤 링크를 돌려준다. 문자나 이메일을 골랐으면 링크를 보낸다. 한 자리라도 "
            + "쓸 수 없으면 아무것도 발권하지 않는다. 작성 중인 행사면 409 DRAFT_EVENT_NOT_INVITABLE, 판매 대기인데 확인하지 않았으면 409 "
            + "INVITATION_CONFIRMATION_REQUIRED(확인 창을 띄우고 confirmed로 다시 부른다), 끝났거나 취소된 회차면 409 SESSION_NOT_INVITABLE, "
            + "같은 날 두 회차면 409 ONE_SESSION_PER_DATE, 좌석인데 회차가 여럿이면 409 SEATS_NEED_SINGLE_SESSION. 꺼졌거나 구역이 없는 좌석이면 "
            + "409 SEAT_NOT_INVITABLE, 예매가 마감되기 전에 관계자석이 아닌 좌석이면 409 INVITATION_NEEDS_EXCLUDED_SEAT, 이미 쓴 좌석이면 409 "
            + "SEAT_TAKEN_FOR_INVITATION. 연락처 없이 문자 · 이메일을 고르면 409 CONTACT_REQUIRED_FOR_DELIVERY. " + REJECTIONS
            + " 운영진 조작 기록에 남는다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IssuedInvitationsResponse issue(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId, @Valid @RequestBody IssueInvitationsRequest request) {
        return IssuedInvitationsResponse.from(issueInvitationsUseCase.issue(request.toCommand(actingStaff, eventId)));
    }

    @Operation(summary = "초대권 회수", description = "고른 티켓이나 남은 티켓 전부를 무효로 하고 자리를 걸기 전 상태로 돌린다. 회차가 끝났으면 409 "
            + "SESSION_NOT_INVITABLE, 이미 회수한 티켓을 고르면 409 TICKET_ALREADY_CANCELLED, 그 초대권에 없는 티켓이면 404 TICKET_NOT_FOUND. "
            + INVITATION_REJECTIONS + " 운영진 조작 기록에 남는다.")
    @PostMapping("/{invitationId}/recall")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recall(@CurrentStaff ActingStaff actingStaff, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long invitationId, @Valid @RequestBody RecallInvitationRequest request) {
        recallInvitationUseCase.recall(request.toCommand(actingStaff, eventId, invitationId));
    }

    @Operation(summary = "초대권 링크 다시 보내기", description = "같은 링크를 문자나 이메일로 보낸다. 새로 적은 연락처는 초대권에 남고 앞으로의 알림도 이 "
            + "수단으로 간다. 고른 수단의 연락처가 없으면 409 CONTACT_REQUIRED_FOR_DELIVERY. " + INVITATION_REJECTIONS
            + " 운영진 조작 기록에 남는다.")
    @PostMapping("/{invitationId}/resend")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resend(@CurrentStaff ActingStaff actingStaff, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long invitationId, @Valid @RequestBody ResendInvitationRequest request) {
        resendInvitationUseCase.resend(request.toCommand(actingStaff, eventId, invitationId));
    }
}
