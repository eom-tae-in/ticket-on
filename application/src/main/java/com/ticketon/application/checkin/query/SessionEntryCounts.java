package com.ticketon.application.checkin.query;

import java.time.Instant;
import java.util.List;

/**
 * 한 회차의 입장 숫자. 입장 기록이 지워지기 전과 뒤가 같다.
 *
 * @param bookedEntered        입장한 예매 티켓 수. 재입장과 강제 통과로 여러 번 들어가도 한 장이다
 * @param invitedEntered       입장한 초대권 티켓 수
 * @param ticketlessEntries    [티켓 없이 입장 처리]를 한 횟수
 * @param ticketlessHeadCount  그 인원의 합
 * @param minutes              입구와 분마다의 수. 하나도 없는 분은 없다
 * @param recordsDeleted       30일이 지나 기록은 지워지고 숫자만 남았는지
 */
public record SessionEntryCounts(int bookedEntered, int invitedEntered, int ticketlessEntries, int ticketlessHeadCount,
        List<EntranceMinute> minutes, boolean recordsDeleted) {

    public SessionEntryCounts {
        minutes = List.copyOf(minutes);
    }

    public int entered() {
        return bookedEntered + invitedEntered;
    }

    public int forced() {
        return minutes.stream().mapToInt(EntranceMinute::forced).sum();
    }

    /**
     * 한 입구의 한 분.
     *
     * @param entered 그때 처음 들어간 티켓 수
     * @param forced  그때 강제 통과한 수
     */
    public record EntranceMinute(long entranceId, Instant minute, int entered, int forced) {
    }
}
