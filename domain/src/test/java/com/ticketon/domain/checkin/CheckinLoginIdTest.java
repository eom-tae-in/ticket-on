package com.ticketon.domain.checkin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("검표 아이디")
class CheckinLoginIdTest {

    @Test
    @DisplayName("태블릿 자판이 첫 글자를 대문자로 바꾸거나 공백을 붙여도 같은 아이디다")
    void forgivesKeyboard() {
        assertThat(CheckinLoginId.of(" Gate-482913 ")).isEqualTo(CheckinLoginId.issue("482913"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "482913", "gate-48291", "gate-4829130", "junghoon@example.com"})
    @DisplayName("다른 꼴은 저장소에 묻지 않는다")
    void otherForms(String input) {
        assertThat(CheckinLoginId.isValid(input)).isFalse();
        assertThatIllegalArgumentException().isThrownBy(() -> CheckinLoginId.of(input));
    }
}
