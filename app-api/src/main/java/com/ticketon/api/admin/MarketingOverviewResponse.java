package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.account.query.SentMarketingMail;
import com.ticketon.application.admin.port.in.MarketingOverviewResult;
import com.ticketon.common.KoreanTime;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.OffsetDateTime;
import java.util.List;

/** 마케팅 발송 화면({@link MarketingOverviewResult}). */
@Schema(description = "마케팅 발송 화면")
public record MarketingOverviewResponse(
        @Schema(description = "지금 보내면 받을 사람 수", example = "1284", requiredMode = REQUIRED)
        int recipients,

        @Schema(description = "메일 끝에 붙는 보낸 곳", example = "ticket-on · contact@example.com", requiredMode = REQUIRED)
        String sender,

        @ArraySchema(arraySchema = @Schema(description = "보낸 메일 — 최근 것부터 20개까지", requiredMode = REQUIRED))
        List<SentMarketingMailItem> recent) {

    static MarketingOverviewResponse from(MarketingOverviewResult result) {
        return new MarketingOverviewResponse(result.recipients(), result.sender().signature(),
                result.recent().stream().map(SentMarketingMailItem::from).toList());
    }

    /** 보낸 메일 한 건. */
    @Schema(description = "보낸 광고 메일 한 건")
    public record SentMarketingMailItem(
            @Schema(description = "메일 id", requiredMode = REQUIRED)
            long marketingMailId,

            @Schema(description = "(광고)를 뺀 제목", requiredMode = REQUIRED)
            String title,

            @Schema(description = "받을 사람 수", requiredMode = REQUIRED)
            int recipients,

            @Schema(description = "아직 보내지 않은 사람 수", requiredMode = REQUIRED)
            int waiting,

            @Schema(description = "보내기를 누른 시각", requiredMode = REQUIRED)
            OffsetDateTime requestedAt) {

        static SentMarketingMailItem from(SentMarketingMail mail) {
            return new SentMarketingMailItem(mail.id(), mail.title(), mail.recipients(), mail.waiting(),
                    mail.requestedAt().atZone(KoreanTime.ZONE).toOffsetDateTime());
        }
    }
}
