package com.ticketon.application.eventchange.port.in;

import java.util.List;

/**
 * 취소하면 돌려줄 것 — 버튼을 누르기 전에 보여 준다. 그사이 예매가 늘거나 줄면 실제 금액은 달라진다.
 *
 * @param bookers           예매자 수(사람)
 * @param tickets           환불하는 예매 티켓 장수 — 그날 몫만 돌려받는 묶음권도 한 장이다
 * @param invitationTickets 함께 못 쓰게 되는 초대권 티켓 장수
 * @param refundLines       구역과 금액이 같은 티켓끼리 묶은 환불
 * @param refundAmount      환불 합계(원)
 * @param compensation      배상 합계(원). 불가항력이면 관리자가 확인할 때까지 보류한다
 */
public record CancellationImpact(int bookers, int tickets, int invitationTickets, List<RefundLine> refundLines, long refundAmount,
        long compensation) {

    public CancellationImpact {
        refundLines = List.copyOf(refundLines);
    }

    /**
     * "R석 52장 × 40,000원".
     *
     * @param zoneName   구역 이름
     * @param count      장수
     * @param unitAmount 한 장에 돌려줄 돈(원)
     */
    public record RefundLine(String zoneName, int count, long unitAmount) {

        public long total() {
            return count * unitAmount;
        }
    }
}
