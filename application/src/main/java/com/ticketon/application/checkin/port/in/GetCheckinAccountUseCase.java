package com.ticketon.application.checkin.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;

/** 행사의 검표 계정 보기 — 운영진 누구나. 비밀번호는 해시로만 있어 다시 보여 줄 수 없다. */
public interface GetCheckinAccountUseCase {

    CheckinAccountResult get(ActingStaff actingStaff, long eventId);
}
