package com.ticketon.application.booking.port.out;

import com.ticketon.application.booking.query.DayBeforeReminder;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 공연 전날 리마인더 저장소 — 나가는 포트. 관객 · 회차 · 날짜마다 한 번만 보낸다. */
public interface DayBeforeReminderRepository {

    /**
     * 그 날짜의 회차를 볼 표가 있고 아직 알리지 않은 관객. 취소된 회차와 표, 포기한 날, 초대권은 없다. 행사 · 회차 차례.
     */
    List<DayBeforeReminder> findUnsentFor(LocalDate sessionDate);

    /** 보냈다고 남긴다. @return 이미 남아 있었으면 false */
    boolean recordSent(DayBeforeReminder reminder, LocalDate sessionDate, Instant sentAt);

    /** 그 날짜보다 앞선 회차의 기록을 지운다. */
    void deleteBefore(LocalDate sessionDate);
}
