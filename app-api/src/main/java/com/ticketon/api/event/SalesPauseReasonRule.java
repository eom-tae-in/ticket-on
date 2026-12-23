package com.ticketon.api.event;

import com.ticketon.domain.event.SalesPauseReason;
import com.ticketon.domain.policy.QuantityPolicy;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 판매 중단 사유 규칙 — 도메인 {@link SalesPauseReason}과 같은 규칙(한 줄, 길이)으로 본다. 비워도 된다. */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = SalesPauseReasonRule.Validator.class)
public @interface SalesPauseReasonRule {

    String message() default "사유는 줄바꿈 없이 " + QuantityPolicy.SALES_PAUSE_REASON_MAXIMUM_LENGTH + "자 이하로 입력해 주세요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    final class Validator implements ConstraintValidator<SalesPauseReasonRule, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return SalesPauseReason.isAcceptable(value);
        }
    }
}
