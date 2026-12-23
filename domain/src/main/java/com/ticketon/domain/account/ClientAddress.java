package com.ticketon.domain.account;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Objects;

/**
 * 접속 주소 — 로그인 시도를 어디서 했는지 가른다(docs/01 "로그인 시도 제한").
 * <p>
 * IPv6은 앞 64비트만 본다. 가정이나 휴대폰 회선 하나가 뒤 64비트를 마음대로 바꿔 쓸 수 있어, 전부 비교하면 주소를 바꿔 가며 제한을 피한다.
 *
 * @param value 비교할 값 — IPv4는 그대로, IPv6은 앞 64비트에 "/64"를 붙인 것
 */
public record ClientAddress(String value) {

    private static final int IPV6_NETWORK_BYTES = 8;

    public ClientAddress {
        Objects.requireNonNull(value, "value");
        if (value.isBlank()) {
            throw new IllegalArgumentException("접속 주소가 비어 있습니다");
        }
    }

    /**
     * 서버가 본 접속 주소로 만든다.
     *
     * @param address IPv4 또는 IPv6 주소
     * @throws IllegalArgumentException IP 주소 모양이 아니면
     */
    public static ClientAddress of(String address) {
        Objects.requireNonNull(address, "address");
        InetAddress parsed = InetAddress.ofLiteral(address);
        if (parsed instanceof Inet6Address) {
            byte[] network = Arrays.copyOf(Arrays.copyOf(parsed.getAddress(), IPV6_NETWORK_BYTES), parsed.getAddress().length);
            return new ClientAddress(withoutScope(network) + "/64");
        }
        return new ClientAddress(parsed.getHostAddress());
    }

    private static String withoutScope(byte[] network) {
        try {
            return InetAddress.getByAddress(network).getHostAddress();
        } catch (UnknownHostException exception) {
            throw new IllegalStateException("IPv6 주소 길이가 맞지 않습니다", exception);
        }
    }
}
