package com.ticketon.api.event;

import com.ticketon.api.error.ErrorResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 예매자에게 알릴지 물을 수 있는 API — 409가 두 모양이라고 명세에 적는다. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@ApiResponse(responseCode = "409", description = "예매자에게 알릴지 골라야 하거나(CHANGE_NOTICE_REQUIRED) 지금 바꿀 수 없다",
        content = @Content(mediaType = "application/json",
                schema = @Schema(oneOf = {ChangeNoticeRequiredResponse.class, ErrorResponse.class})))
@interface AsksChangeNotice {
}
