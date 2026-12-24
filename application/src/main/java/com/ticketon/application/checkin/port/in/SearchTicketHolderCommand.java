package com.ticketon.application.checkin.port.in;

import com.ticketon.domain.account.PhoneNumber;
import java.util.Objects;

/**
 * 수동 검색 입력.
 *
 * @param phoneNumber 전화번호 전체 — 첫 검색으로 한 사람을 못 찾았을 때만 적는다. 있으면 이름과 상관없이 이것으로 찾는다. 첫 검색이면 null
 */
public record SearchTicketHolderCommand(CheckinDevice device, String name, String lastFourDigits, PhoneNumber phoneNumber) {

    public SearchTicketHolderCommand {
        Objects.requireNonNull(device, "device");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(lastFourDigits, "lastFourDigits");
    }

    /** 이름과 전화번호는 개인정보라 남기지 않는다. */
    @Override
    public String toString() {
        return "SearchTicketHolderCommand[" + device.account().principalName() + "]";
    }
}
