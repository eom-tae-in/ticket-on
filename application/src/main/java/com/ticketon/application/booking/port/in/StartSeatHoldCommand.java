package com.ticketon.application.booking.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.EventViewingPass;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;

/**
 * 선점 시작 입력.
 *
 * @param account 로그인한 관객
 * @param publicAddress 행사 공개 주소
 * @param viewingPass 암호 보호 행사의 암호를 맞힌 열람 허용. 없으면 null
 * @param sessionIds 고른 회차. 묶음권이 아니면 하나, 묶음권이면 날짜마다 하나씩
 * @param bundleProductId 묶음권이면 그 상품
 */
public record StartSeatHoldCommand(AccountRef account, EventPublicAddress publicAddress, EventViewingPass viewingPass, List<Long> sessionIds,
        OptionalLong bundleProductId) {

    public StartSeatHoldCommand {
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(publicAddress, "publicAddress");
        Objects.requireNonNull(bundleProductId, "bundleProductId");
        sessionIds = List.copyOf(sessionIds);
        if (sessionIds.isEmpty() || (bundleProductId.isEmpty() && sessionIds.size() > 1)) {
            throw new IllegalArgumentException("묶음권이 아니면 회차는 하나입니다: " + sessionIds);
        }
    }
}
