package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "QR 스캔 요청")
public record ScanTicketRequest(
        @Schema(description = "찍은 글자 그대로", requiredMode = REQUIRED)
        @NotNull(message = "QR을 다시 찍어 주세요.")
        String qrText,

        @Schema(description = "[그래도 입장 처리]를 눌렀는지", requiredMode = REQUIRED)
        @NotNull(message = "입장 처리 방법을 알려 주세요.")
        Boolean force) {

    /** QR 열쇠는 비밀 값이라 로그에 남기지 않는다. */
    @Override
    public String toString() {
        return "ScanTicketRequest[qrText=****, force=" + force + "]";
    }
}
