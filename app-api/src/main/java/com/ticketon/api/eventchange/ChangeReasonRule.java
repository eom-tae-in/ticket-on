package com.ticketon.api.eventchange;

import com.ticketon.domain.eventchange.ChangeReason;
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

/** 관객에게 전할 변경 사유의 규칙 — 도메인 {@link ChangeReason}과 같다. 값이 없으면 다른 규칙이 본다. */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ChangeReasonRule.Validator.class)
public @interface ChangeReasonRule {

    String message() default "사유는 " + QuantityPolicy.CHANGE_REASON_MAXIMUM_LENGTH + "자까지 입력해 주세요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    final class Validator implements ConstraintValidator<ChangeReasonRule, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || ChangeReason.isAcceptable(value);
        }
    }
}
