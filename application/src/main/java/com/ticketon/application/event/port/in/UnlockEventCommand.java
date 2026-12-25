package com.ticketon.application.event.port.in;

import com.ticketon.domain.account.ClientAddress;
import com.ticketon.domain.event.EventPassword;
import com.ticketon.domain.event.EventPublicAddress;
import java.util.Objects;

/**
 * 관객이 암호 보호 행사의 암호를 적었다.
 *
 * @param clientAddress 이어서 틀리면 그 접속 주소를 잠시 막는다
 */
public record UnlockEventCommand(EventPublicAddress publicAddress, EventPassword password, ClientAddress clientAddress) {

    public UnlockEventCommand {
        Objects.requireNonNull(publicAddress, "publicAddress");
        Objects.requireNonNull(password, "password");
        Objects.requireNonNull(clientAddress, "clientAddress");
    }
}
