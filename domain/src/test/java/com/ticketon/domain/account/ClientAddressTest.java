package com.ticketon.domain.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("접속 주소")
class ClientAddressTest {

    @Test
    @DisplayName("IPv4는 그대로 비교한다. IPv6 모양으로 적힌 IPv4도 같은 주소다")
    void comparesWholeIpv4() {
        assertThat(ClientAddress.of("203.0.113.7")).isNotEqualTo(ClientAddress.of("203.0.113.8"));
        assertThat(ClientAddress.of("::ffff:203.0.113.7")).isEqualTo(ClientAddress.of("203.0.113.7"));
    }

    @Test
    @DisplayName("IPv6은 앞 64비트가 같으면 같은 주소다 — 뒤 64비트는 회선 하나가 마음대로 바꿀 수 있다")
    void comparesIpv6Network() {
        ClientAddress address = ClientAddress.of("2001:db8:1:2:aaaa::1");

        assertThat(address).isEqualTo(ClientAddress.of("2001:db8:1:2:bbbb::9"));
        assertThat(address).isNotEqualTo(ClientAddress.of("2001:db8:1:3:aaaa::1"));
        assertThat(address.value()).endsWith("/64");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "localhost"})
    @DisplayName("IP 주소 모양이 아니면 받지 않는다")
    void rejectsNonAddress(String input) {
        assertThatIllegalArgumentException().isThrownBy(() -> ClientAddress.of(input));
    }
}
