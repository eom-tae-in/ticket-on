package com.ticketon.api.eventchange;

import com.ticketon.domain.event.PerformerChange;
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

/** 출연자 변경 알림의 내용 규칙 — 도메인 {@link PerformerChange}와 같다. 값이 없으면 다른 규칙이 본다. */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = PerformerChangeDescriptionRule.Validator.class)
public @interface PerformerChangeDescriptionRule {

    String message() default "바뀐 내용은 한 줄로 " + QuantityPolicy.PERFORMER_CHANGE_DESCRIPTION_MAXIMUM_LENGTH + "자까지 입력해 주세요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    final class Validator implements ConstraintValidator<PerformerChangeDescriptionRule, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || PerformerChange.isAcceptableDescription(value);
        }
    }
}
