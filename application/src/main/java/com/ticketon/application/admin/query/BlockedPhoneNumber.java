package com.ticketon.application.admin.query;

import com.ticketon.domain.account.PhoneNumber;
import java.time.Instant;

/** 이용 정지된 채 탈퇴해 다시 가입할 수 없는 번호. */
public record BlockedPhoneNumber(PhoneNumber phoneNumber, Instant blockedAt) {
}
