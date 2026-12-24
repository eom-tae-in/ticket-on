package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.organizer.OrganizerTypeCode;
import com.ticketon.application.admin.port.in.OrganizerInformationReviewResult;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.organizer.InformationRequestStatus;
import com.ticketon.domain.organizer.OrganizerInformationRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.OffsetDateTime;

/** 비사업자 주최자 정보 제공 요청의 처리 화면({@link OrganizerInformationReviewResult}). */
@Schema(description = "주최자 정보 제공 요청의 처리 화면")
public record OrganizerInformationReviewResponse(
        @Schema(description = "요청 id", requiredMode = REQUIRED) long requestId,
        @Schema(description = "상태", requiredMode = REQUIRED) InformationRequestStatusCode status,
        @Schema(description = "등록한 시각", requiredMode = REQUIRED) OffsetDateTime registeredAt,
        @Schema(description = "주최자 id", requiredMode = REQUIRED) long organizerId,
        @Schema(description = "주최자명", example = "골목사진회", requiredMode = REQUIRED) String organizerName,
        @Schema(description = "요청한 곳", example = "전자거래분쟁조정위원회", requiredMode = REQUIRED) String requester,
        @Schema(description = "사건번호. 없으면 null", nullable = true) String caseNumber,
        @Schema(description = "행사 이름", requiredMode = REQUIRED) String eventTitle,
        @Schema(description = "보이는 예매번호", example = "...0078", requiredMode = REQUIRED) String bookingNumber,
        @Schema(description = "받을 관객의 이메일. 탈퇴했으면 null", nullable = true) String audienceEmail,
        @Schema(description = "개인인지 단체인지", requiredMode = REQUIRED) OrganizerTypeCode organizerType,
        @Schema(description = "제공할 이름이나 단체명", requiredMode = REQUIRED) String contactName,
        @Schema(description = "제공할 연락처", example = "010-3579-1246", requiredMode = REQUIRED) String contactPhoneNumber,
        @Schema(description = "제공했으면 그 근거. 아니면 null", nullable = true) InformationProvisionGroundCode ground,
        @Schema(description = "거절했으면 그 까닭. 아니면 null", nullable = true) String rejectionReason,
        @Schema(description = "처리한 시각. 기다리는 중이면 null", nullable = true) OffsetDateTime closedAt) {

    static OrganizerInformationReviewResponse from(OrganizerInformationReviewResult result) {
        OrganizerInformationRequest request = result.request();
        return new OrganizerInformationReviewResponse(request.id().orElseThrow(), InformationRequestStatusCode.from(request.status()),
                korean(request.registeredAt()), request.organizerId(), result.organizerName(), request.requester(), request.caseNumber().orElse(null),
                result.eventTitle(), result.bookingNumber(), result.audienceEmail(), OrganizerTypeCode.from(result.contact().type()),
                result.contact().name(), result.contact().phoneNumber(), request.ground().map(InformationProvisionGroundCode::from).orElse(null),
                request.rejectionReason().orElse(null), request.closedAt().map(OrganizerInformationReviewResponse::korean).orElse(null));
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    /** 요청의 상태. */
    @Schema(description = "WAITING 확인 전, PROVIDED 제공함, REJECTED 거절함")
    public enum InformationRequestStatusCode {
        WAITING, PROVIDED, REJECTED;

        static InformationRequestStatusCode from(InformationRequestStatus status) {
            return switch (status) {
                case WAITING -> WAITING;
                case PROVIDED -> PROVIDED;
                case REJECTED -> REJECTED;
            };
        }
    }
}
