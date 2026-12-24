package com.ticketon.application.checkin.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;

/** 검표 계정 만들기 — 운영진 누구나, 행사가 끝날 때까지. 행사마다 하나다. */
public interface IssueCheckinAccountUseCase {

    IssuedCheckinAccountResult issue(ActingStaff actingStaff, long eventId);
}
