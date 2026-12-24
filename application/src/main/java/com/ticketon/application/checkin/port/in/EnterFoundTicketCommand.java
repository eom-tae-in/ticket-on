package com.ticketon.application.checkin.port.in;

import java.util.Objects;

/** 찾은 표의 입장 처리 입력. {@code force}는 [그래도 입장 처리]를 눌렀는지다. */
public record EnterFoundTicketCommand(CheckinDevice device, long ticketId, boolean force) {

    public EnterFoundTicketCommand {
        Objects.requireNonNull(device, "device");
    }
}
