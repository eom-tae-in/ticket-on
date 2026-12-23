package com.ticketon.application.booking.port.in;

import com.ticketon.domain.event.SeatAttribute;
import com.ticketon.domain.event.ZoneKind;
import java.util.List;

/**
 * 좌석(매수) 선택 화면 — 구역 색 · 가격 · 범례와 블록 · 좌석의 자리(docs/13 "좌석 선택 화면"). <b>좌석 번호 표기("12열 7번")와 블록 이름은 넣지
 * 않는다</b>(docs/02 "관객에게는 번호를 보여주지 않습니다").
 *
 * @param stage       무대 위치. 정하지 않았으면 null
 * @param zones       구역 — 도면 차례. 묶음권이면 그 묶음권을 파는 구역만
 * @param blocks      블록과 그 좌석. 묶음권이면 비어 있다
 * @param secondsLeft 서버 기준 남은 시간(초)
 */
public record SeatSelectionResult(Point stage, List<ZoneChoice> zones, List<Block> blocks, long secondsLeft) {

    public SeatSelectionResult {
        zones = List.copyOf(zones);
        blocks = List.copyOf(blocks);
    }

    /** 도면 위의 한 점. */
    public record Point(int x, int y) {
    }

    /**
     * 구역 한 줄 — 색과 가격.
     *
     * @param regularPrice 정가(원) — 회차 가격 또는 묶음권 가격
     * @param currentPrice 지금 담으면 낼 가격(원) — 조기예매가 열려 있으면 그 가격
     * @param remaining    수량형이면 남은 자리. 묶음권이면 고른 회차 가운데 가장 적은 것. 지정형이면 null
     */
    public record ZoneChoice(long zoneId, ZoneKind kind, String name, String color, long regularPrice, long currentPrice, Integer remaining) {
    }

    /**
     * 블록 — 화면이 위치 · 각도와 좌석의 격자 자리로 그린다. 팔지 않는 칸(통로 · 구역 없는 좌석)은 빠져 격자가 비어 보인다.
     *
     * @param rows    격자의 가로줄 수
     * @param columns 격자의 세로줄 수
     */
    public record Block(Point position, int angleDegrees, int rows, int columns, List<SeatChoice> seats) {

        public Block {
            seats = List.copyOf(seats);
        }
    }

    /**
     * 좌석 하나.
     *
     * @param gridRow    격자의 몇째 가로줄(1부터)
     * @param gridColumn 그 줄의 몇째 칸(1부터)
     */
    public record SeatChoice(long seatId, int gridRow, int gridColumn, long zoneId, SeatAttribute attribute, SeatChoiceState state) {
    }

    /** 관객에게 보이는 좌석 상태 — 왜 고를 수 없는지는 가르지 않는다(모두 회색이다). */
    public enum SeatChoiceState {

        /** 빈자리 — 누를 수 있다. */
        AVAILABLE,

        /** 내가 고른 좌석. */
        MINE,

        /** 고를 수 없다 — 다른 관객이 골랐거나 팔렸거나 팔지 않는 좌석이다. */
        UNAVAILABLE
    }
}
