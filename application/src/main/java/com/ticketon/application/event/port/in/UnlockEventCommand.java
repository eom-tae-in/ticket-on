package com.ticketon.application.event.port.in;

import com.ticketon.domain.event.EventPassword;
import com.ticketon.domain.event.EventPublicAddress;
import java.util.Objects;

/** 관객이 암호 보호 행사의 암호를 적었다. */
public record UnlockEventCommand(EventPublicAddress publicAddress, EventPassword password) {

    public UnlockEventCommand {
        Objects.requireNonNull(publicAddress, "publicAddress");
        Objects.requireNonNull(password, "password");
    }
}
