package com.ticketon.api.eventchange;

import com.ticketon.domain.eventchange.ForceMajeureExplanation;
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

/** 불가항력의 까닭 규칙 — 도메인 {@link ForceMajeureExplanation}과 같은 길이로 본다. 주최자 사정이면 비운다. */
@Documented
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ForceMajeureExplanationRule.Validator.class)
public @interface ForceMajeureExplanationRule {

    String message() default "어떤 일이 있었는지 " + QuantityPolicy.FORCE_MAJEURE_EXPLANATION_MAXIMUM_LENGTH + "자 이하로 입력해 주세요.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    final class Validator implements ConstraintValidator<ForceMajeureExplanationRule, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return ForceMajeureExplanation.isAcceptable(value);
        }
    }
}
