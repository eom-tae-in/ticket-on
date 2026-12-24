package com.ticketon.api.event;

import com.ticketon.application.event.port.in.ChangeNoticeRequiredException;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 예매자에게 알릴지 묻는 409. 비교와 예매자 수를 함께 주느라 공통 처리(ApiExceptionHandler)보다 먼저 받는다. 이 응답이 나오는 API가 명세에 직접 적으므로
 * 모든 API의 공통 응답에는 싣지 않는다.
 */
@Hidden
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ChangeNoticeExceptionHandler {

    @ExceptionHandler(ChangeNoticeRequiredException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ChangeNoticeRequiredResponse handle(ChangeNoticeRequiredException exception) {
        return ChangeNoticeRequiredResponse.from(exception);
    }
}
