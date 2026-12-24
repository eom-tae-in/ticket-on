package com.ticketon.application.invitation.port.in;

import java.util.List;

/**
 * 초대에 쓸 수 있는 자리. 예매가 마감되기 전에는 관계자석만, 마감된 뒤에는 안 팔린 일반 자리도다(docs/09 "판매가 끝난 뒤에도 됩니다").
 *
 * @param seatIds       쓸 수 있는 좌석. 회차를 여럿 골랐으면 비어 있다 — 묶음권 초대는 수량형만 된다
 * @param quantityZones 수량형 구역마다 초대할 수 있는 사람 수 — 고른 회차 가운데 가장 적은 수
 */
public record InvitablePlacesResult(List<Long> seatIds, List<InvitableZone> quantityZones) {

    public InvitablePlacesResult {
        seatIds = List.copyOf(seatIds);
        quantityZones = List.copyOf(quantityZones);
    }

    /**
     * @param zoneId    구역 id
     * @param headcount 초대할 수 있는 사람 수
     */
    public record InvitableZone(long zoneId, int headcount) {
    }
}
