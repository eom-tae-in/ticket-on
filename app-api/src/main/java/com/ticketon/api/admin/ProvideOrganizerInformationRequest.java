package com.ticketon.api.admin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** 비사업자 주최자 정보 제공. */
@Schema(description = "주최자 정보 제공")
public record ProvideOrganizerInformationRequest(
        @Schema(description = "제공 근거", requiredMode = REQUIRED)
        @NotNull(message = "제공 근거를 선택해 주세요.")
        InformationProvisionGroundCode ground) {
}
