package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.admin.port.in.FoundAudienceResult;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.account.OAuthProvider;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** 관리자가 찾은 관객({@link FoundAudienceResult}). */
@Schema(description = "관리자가 찾은 관객")
public record FoundAudienceResponse(
        @Schema(description = "관객 계정 id", requiredMode = REQUIRED)
        long audienceAccountId,

        @Schema(description = "이름", example = "김하늘", requiredMode = REQUIRED)
        String name,

        @Schema(description = "이메일", example = "haneul@example.com", requiredMode = REQUIRED)
        String email,

        @Schema(description = "전화번호 — 숫자만", example = "01000003333", requiredMode = REQUIRED)
        String phoneNumber,

        @Schema(description = "가입한 날", requiredMode = REQUIRED)
        LocalDate signedUpOn,

        @ArraySchema(arraySchema = @Schema(description = "연결한 소셜 로그인", requiredMode = REQUIRED))
        List<LinkedProviderCode> linkedProviders,

        @Schema(description = "최근 30일에 낸 신고 수", example = "12", requiredMode = REQUIRED)
        int recentReports,

        @Schema(description = "이용 정지 중인지", requiredMode = REQUIRED)
        boolean suspended,

        @Schema(description = "이용 정지할 수 있는지. 이메일 인증을 마치지 않은 계정은 할 수 없다", requiredMode = REQUIRED)
        boolean suspendable,

        @ArraySchema(arraySchema = @Schema(description = "이용 정지 이력 — 최근 것부터", requiredMode = REQUIRED))
        List<AudienceSuspensionItem> suspensions) {

    static FoundAudienceResponse from(FoundAudienceResult result) {
        AudienceAccount account = result.account();
        return new FoundAudienceResponse(account.id().orElseThrow(), account.personalInformation().name(),
                account.personalInformation().email().value(), account.personalInformation().phoneNumber().digits(),
                KoreanTime.toDate(account.signedUpAt()), result.facts().linkedProviders().stream().map(LinkedProviderCode::from).toList(),
                result.facts().recentReports(), account.isSuspended(), account.status() == AudienceAccountStatus.ACTIVE,
                account.suspensions().reversed().stream().map(suspension -> new AudienceSuspensionItem(suspension.reason(),
                        korean(suspension.suspendedAt()), suspension.isLifted() ? korean(suspension.liftedAt()) : null)).toList());
    }

    private static OffsetDateTime korean(Instant instant) {
        return instant.atZone(KoreanTime.ZONE).toOffsetDateTime();
    }

    /** 연결한 소셜 로그인. */
    @Schema(description = "소셜 로그인")
    public enum LinkedProviderCode {
        KAKAO, GOOGLE;

        static LinkedProviderCode from(OAuthProvider provider) {
            return switch (provider) {
                case KAKAO -> KAKAO;
                case GOOGLE -> GOOGLE;
            };
        }
    }

    /** 이용 정지 한 번. */
    @Schema(description = "관객 이용 정지 한 번")
    public record AudienceSuspensionItem(
            @Schema(description = "사유", requiredMode = REQUIRED)
            String reason,

            @Schema(description = "정지한 시각", requiredMode = REQUIRED)
            OffsetDateTime suspendedAt,

            @Schema(description = "해제한 시각. 정지 중이면 null", nullable = true)
            OffsetDateTime liftedAt) {
    }
}
