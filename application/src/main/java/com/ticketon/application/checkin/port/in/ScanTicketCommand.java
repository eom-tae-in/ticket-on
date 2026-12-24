package com.ticketon.application.checkin.port.in;

import java.util.Objects;

/**
 * QR 스캔 입력.
 *
 * @param qrText 찍은 글자 그대로 — 우리 QR이 아닐 수도 있다
 * @param force  [그래도 입장 처리]를 눌렀는지. 이미 입장한 티켓이 아니면 뜻이 없다
 */
public record ScanTicketCommand(CheckinDevice device, String qrText, boolean force) {

    public ScanTicketCommand {
        Objects.requireNonNull(device, "device");
        Objects.requireNonNull(qrText, "qrText");
    }
}
