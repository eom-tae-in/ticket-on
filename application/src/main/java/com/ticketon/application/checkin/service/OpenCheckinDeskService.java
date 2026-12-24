package com.ticketon.application.checkin.service;

import com.ticketon.application.checkin.port.in.CheckinDeskResult;
import com.ticketon.application.checkin.port.in.CheckinDevice;
import com.ticketon.application.checkin.port.in.OpenCheckinDeskUseCase;
import com.ticketon.application.event.port.in.EntranceResult;
import com.ticketon.domain.event.EventDate;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import com.ticketon.domain.event.TimedSessionTime;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OpenCheckinDeskService implements OpenCheckinDeskUseCase {

    private final CheckinDesks desks;
    private final Clock clock;

    OpenCheckinDeskService(CheckinDesks desks, Clock clock) {
        this.desks = desks;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public CheckinDeskResult open(CheckinDevice device) {
        CheckinDesk desk = desks.open(device);
        return new CheckinDeskResult(desk.event().basicInformation().title().value(),
                desk.event().bookingSettings().ageRestriction().isRestricted(), device.isStaff(),
                desk.hours().currentSession(clock.instant()).map(session -> sessionOf(desk, session)).orElse(null),
                desk.entrances().entrances().stream()
                        .map(entrance -> new EntranceResult(entrance.id().orElseThrow(), entrance.name().value()))
                        .toList(),
                desk.chosenEntrance().map(entrance -> entrance.id().orElseThrow()).orElse(null));
    }

    private static CheckinDeskResult.Session sessionOf(CheckinDesk desk, EventSession session) {
        EventSchedule schedule = desk.schedule();
        EventDate date = schedule.dateOf(session.id().orElseThrow());
        return new CheckinDeskResult.Session(date.date(), session.time().map(TimedSessionTime::startTime).orElse(null),
                schedule.dates().indexOf(date) + 1, schedule.dates().size(), desk.hours().opensAt(schedule.timesOf(session)));
    }
}
