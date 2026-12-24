package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.application.checkin.port.in.ManualSearchResult;
import com.ticketon.domain.checkin.ManualSearchStep;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "수동 검색 결과")
public record ManualSearchResponse(
        @Schema(description = "어디까지 찾았는지", requiredMode = REQUIRED)
        ManualSearchStep step,

        @Schema(description = "화면에 그대로 띄울 문구. 찾았으면 없다", requiredMode = NOT_REQUIRED)
        String message,

        @Schema(description = "전화번호 전체를 적는 칸을 보일지", requiredMode = REQUIRED)
        boolean asksPhoneNumber,

        @Schema(description = "찾은 한 사람의 표 전부. 오늘 들어갈 표가 앞에 있다", requiredMode = REQUIRED)
        List<FoundTicketResponse> tickets) {

    static ManualSearchResponse from(ManualSearchResult result) {
        return new ManualSearchResponse(result.step(), result.step().message(), result.step().asksPhoneNumber(),
                result.tickets().stream()
                        .map(ticket -> new FoundTicketResponse(ticket.ticketId(), ticket.ticketNumber(), ticket.headline(), ticket.detail(),
                                ticket.entered()))
                        .toList());
    }

    @Schema(description = "찾은 표 한 장")
    public record FoundTicketResponse(
            @Schema(description = "티켓 id", example = "2207", requiredMode = REQUIRED)
            long ticketId,

            @Schema(description = "티켓 번호", example = "482915060091-1", requiredMode = REQUIRED)
            String ticketNumber,

            @Schema(description = "크게 보일 자리", example = "12열 7번", requiredMode = REQUIRED)
            String headline,

            @Schema(description = "자리 아래 작게", example = "R석 · 3/14 19:00", requiredMode = REQUIRED)
            String detail,

            @Schema(description = "그 회차에 이미 들어갔는지", requiredMode = REQUIRED)
            boolean entered) {
    }
}
