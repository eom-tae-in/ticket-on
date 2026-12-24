package com.ticketon.application.stats.port.out;

import com.ticketon.application.stats.query.AgeGroupBookers;
import com.ticketon.application.stats.query.SalesAmount;
import com.ticketon.application.stats.query.ZoneTickets;
import java.time.Instant;
import java.util.List;

/** 예매 현황 조회. */
public interface BookingStatusQueryPort {

    /**
     * 회차와 구역마다의 티켓 수. 티켓이 없는 구역은 없다.
     *
     * @param todayStartsAt 오늘(한국 날짜)이 시작한 순간. 이때부터 결제한 예매를 오늘 판매로 센다
     */
    List<ZoneTickets> countTickets(long eventId, Instant todayStartsAt);

    /** 판매액과 환불액. */
    SalesAmount salesAmountOf(long eventId);

    /** 행사 전체와 회차마다의 연령대별 예매자 수. 한 사람의 예매가 여럿이면 가장 나중 예매의 연령대로 센다. */
    List<AgeGroupBookers> countBookersByAgeGroup(long eventId);
}
