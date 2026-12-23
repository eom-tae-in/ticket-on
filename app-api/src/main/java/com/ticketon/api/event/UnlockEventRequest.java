package com.ticketon.api.event;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "암호 보호 행사 열기")
public record UnlockEventRequest(
        @Schema(description = "주최자에게 받은 암호", example = "dawn2026", requiredMode = REQUIRED)
        @NotBlank(message = "암호를 입력해 주세요.")
        @Size(max = 200, message = "암호를 확인해 주세요.")
        String password) {

    @Override
    public String toString() {
        return "UnlockEventRequest[password=****]";
    }
}
