package com.ticketon.api.checkin;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.NOT_REQUIRED;
import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import com.ticketon.api.validation.FilledText;
import com.ticketon.domain.account.PhoneNumber;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

@Schema(description = "수동 검색 요청")
public record ManualSearchRequest(
        @Schema(description = "이름", example = "김서연", requiredMode = REQUIRED)
        @FilledText(message = "이름을 입력해 주세요.")
        String name,

        @Schema(description = "연락처 뒷 4자리", example = "5678", requiredMode = REQUIRED)
        @NotNull(message = "연락처 뒷 4자리를 입력해 주세요.")
        @Pattern(regexp = "[0-9]{4}", message = "연락처 뒷 4자리를 숫자로 입력해 주세요.")
        String lastFourDigits,

        @Schema(description = "전화번호 전체. 첫 검색으로 한 사람을 못 찾았을 때만 보낸다", example = "010-1234-5678", requiredMode = NOT_REQUIRED)
        String phoneNumber) {

    @AssertTrue(message = "전화번호 11자리를 입력해 주세요.")
    @Schema(hidden = true)
    public boolean isPhoneNumberValid() {
        return phoneNumber == null || PhoneNumber.isValid(phoneNumber);
    }

    /** 이름과 전화번호는 개인정보라 로그에 남기지 않는다. */
    @Override
    public String toString() {
        return "ManualSearchRequest[****]";
    }
}
