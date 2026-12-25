package com.ticketon.domain.policy;

import java.time.Duration;
import java.time.LocalTime;
import java.time.Period;
import java.util.List;

/**
 * docs/99 C "시간" 표의 확정 숫자.
 * <p>
 * 날짜·시각은 한국 시각 기준이다. 공연 지연 환급률처럼 99 C에서 시간 표에 함께 적힌 비율도 여기 둔다.
 */
public final class TimePolicy {

    /** 좌석 선택 타이머 — 좌석(또는 매수) 선택 화면 진입부터 쿠폰·정보 확인·동의까지. docs/06 "타이머 두 개" */
    public static final Duration SEAT_SELECTION_TIMER = Duration.ofMinutes(10);

    /** 결제 타이머 — 결제창을 여는 순간 다시 시작. docs/06 "타이머 두 개", "타이머는 결제창을 열면 재설정" */
    public static final Duration PAYMENT_TIMER = Duration.ofMinutes(7);

    /** 예매 종료 기본값 — 회차형은 회차 시작, 종일형은 마지막 입장의 1시간 전. 주최자가 조정한다. docs/06 "예매 종료" */
    public static final Duration DEFAULT_BOOKING_CLOSE_BEFORE_START = Duration.ofHours(1);

    /** 검표 시작 기본값 — 회차형은 회차 시작, 종일형은 운영 시작의 1시간 전부터. 주최자가 조정한다. docs/03·docs/10 "검표 시작 시각" */
    public static final Duration DEFAULT_CHECKIN_OPEN_BEFORE_START = Duration.ofHours(1);

    /**
     * 관객 취소 공제율 기준표 — 소비자분쟁해결기준(공연업). 관람일 10일 전까지 0%(전액 환급) · 9~7일 전 10% · 6~3일 전 20% · 2~1일 전 30% ·
     * 당일(시작 전) 90%. 문서 표와 같이 먼 날부터 적었다.
     * 행사마다 이 표가 처음 값이고, 주최자는 모든 구간에서 공제율이 이 표 이하가 되게만 조정한다.
     * 99 C 표에는 없지만 고시가 정한 값이라 확정이다(docs/99 A-1). docs/08 "법적 기준", "규정은 기준 고정, 관대한 방향만 조정 가능"
     */
    public static final List<CancellationFeeTier> STANDARD_CANCELLATION_FEE_TIERS = List.of(
            CancellationFeeTier.of(10, 0),
            CancellationFeeTier.of(7, 10),
            CancellationFeeTier.of(3, 20),
            CancellationFeeTier.of(1, 30),
            CancellationFeeTier.of(0, 90));

    /**
     * 예매 직후 전액 환급 기간 — 예매 후 24시간 이내에 취소하면, 관람일 3일 전까지라는 조건 아래({@link #FULL_REFUND_AFTER_BOOKING_MINIMUM_DAYS_BEFORE})
     * 공제 없이 전액 환급. 기준표에 늘 붙는 예외라 주최자가 조정한 규정에도 그대로 붙는다.
     * 99 C 표에는 없지만 고시가 정한 값이라 확정이다(docs/99 A-1). docs/08 "법적 기준"
     */
    public static final Duration FULL_REFUND_PERIOD_AFTER_BOOKING = Duration.ofHours(24);

    /**
     * 예매 직후 전액 환급의 조건 — 관람일 3일 전까지(관람일까지 남은 달력 일수가 3 이상). 2일 전부터는 예매 직후라도 기준표대로 공제한다.
     * 99 C 표에는 없지만 고시가 정한 값이라 확정이다(docs/99 A-1). docs/08 "법적 기준"
     */
    public static final int FULL_REFUND_AFTER_BOOKING_MINIMUM_DAYS_BEFORE = 3;

    /** 회차 시간 수정 잠금 — 주최자 단독 수정은 그 회차 시작 1주일 전까지. 연기는 예외. docs/04 "예매가 열린 뒤(판매 중) 수정 범위", "회차 연기" */
    public static final Period SESSION_TIME_EDIT_LOCK_BEFORE_START = Period.ofWeeks(1);

    /** 공연 지연 환급 기준 — 주최자 사정으로 예정보다 30분 이상 늦게 시작하면 환급. 30분 미만은 처리 없음. docs/08 "공연 지연" */
    public static final Duration DELAY_REFUND_MINIMUM_DELAY = Duration.ofMinutes(30);

    /** 공연 지연 환급률 — 그 회차에 입장한 티켓의 결제 금액(묶음권은 그날 몫)의 10%. docs/08 "공연 지연" */
    public static final Percent DELAY_REFUND_RATE = Percent.of(10);

    /** 공연 중단 판정 — 예정 공연 시간의 절반 이하만 하고 멈추면 회차 취소와 같게 처리. docs/08 "공연 중단", docs/02 "회차의 시간 정보" */
    public static final Percent INTERRUPTION_MAXIMUM_PLAYED_SHARE = Percent.of(50);

    /**
     * 공연 지연 처리 기한 — 그 행사 정산 완료 전, 그리고 행사 종료 30일 이내. docs/08 "공연 지연", docs/04 "판매 종료는 공연이 끝난 때가 아닙니다"
     * <p>
     * 환급 대상을 정하는 입장 기록이 행사 종료 30일 뒤 삭제되므로 입장 기록 보관 기간과 같은 값이다.
     */
    public static final Period DELAY_HANDLING_DEADLINE_AFTER_EVENT_END =
            RecordRetentionPolicy.ENTRY_RECORD_RETENTION_AFTER_EVENT_END;

    /** 신고 수정 요청 기한 기본값 — 관리자가 요청마다 정한다. 넘기면 관리자가 페이지를 내린다. docs/01 "수정 요청" */
    public static final Period DEFAULT_CORRECTION_REQUEST_DEADLINE = Period.ofDays(3);

    /** 전날 리마인더 발송 시각 — 관람일 전날 한국 시각 낮 12시. 묶음권은 날짜마다. docs/12 "전날 리마인더" */
    public static final LocalTime DAY_BEFORE_REMINDER_TIME = LocalTime.NOON;

    /** 주최자 심사 목표 — 신청서 제출부터 영업일 3일 이내. docs/01 "주최자 신청과 승인" */
    public static final BusinessDays ORGANIZER_REVIEW_TARGET = BusinessDays.of(3);

    /** 정산 목표 — 행사 종료(취소된 행사는 취소 시점) 후 영업일 7일 이내. docs/11 "정산 시점은 행사 종료 후 영업일 7일 이내" */
    public static final BusinessDays SETTLEMENT_TARGET = BusinessDays.of(7);

    /** 작성 중 행사 알림 — 30일 동안 수정이 없으면 알림. 자동 삭제는 하지 않는다. docs/04 "작성 중 행사 관리" */
    public static final Period DRAFT_EVENT_IDLE_NOTICE = Period.ofDays(30);

    /** 작성 중 행사 알림을 보내는 시각 — 매일 오전 10시. 메일을 받는 사람이 일을 시작하는 때다. docs/99 C "작성 중 행사 알림" */
    public static final LocalTime DRAFT_EVENT_IDLE_NOTICE_RUN_TIME = LocalTime.of(10, 0);

    /** 마케팅 수신 동의 재확인 — 동의한 날부터 2년마다 안내한다. docs/12 "마케팅 발송", docs/99 A-6 */
    public static final Period MARKETING_RECONFIRMATION_INTERVAL = Period.ofYears(2);

    /** 마케팅 수신 동의 재확인을 안내하는 시각 — 매일 오전 10시(한국 시각). 다른 안내 메일과 같은 때다. */
    public static final LocalTime MARKETING_RECONFIRMATION_RUN_TIME = LocalTime.of(10, 0);

    /**
     * 보관 기간이 지난 기록(행사 변경 이력 · 알림함 · 발송 이력)을 지우는 시각 — 매일 오전 4시(한국 시각). 사람에게 보내는 것이 없는 정리 작업이라 이용이
     * 가장 적은 때에 돌린다. 지울지는 한국 날짜로 판정한다. docs/99 C "보관 기간이 지난 기록 삭제 작업"
     */
    public static final LocalTime EXPIRED_RECORD_PURGE_RUN_TIME = LocalTime.of(4, 0);

    /** 관객 로그인 비활성 만료 — 오픈 정각이나 입구에서 로그인 화면이 끼면 안 된다. docs/01 "로그인 유지와 링크 유효 시간", docs/99 C "로그인 유지" */
    public static final Duration AUDIENCE_LOGIN_IDLE_TIMEOUT = Duration.ofDays(30);

    /** 주최자 쪽 · 관리자 로그인 비활성 만료 — 돈과 개인정보를 다루는 화면이라 짧게 둔다. 검표 계정은 만료가 없다. docs/01 "로그인 유지와 링크 유효 시간", docs/99 C "로그인 유지" */
    public static final Duration STAFF_AND_ADMIN_LOGIN_IDLE_TIMEOUT = Duration.ofMinutes(30);

    /** 로그인을 이어서 여러 번 틀렸을 때 막는 시간. docs/01 "로그인 시도 제한", docs/99 C "로그인 시도 제한" */
    public static final Duration LOGIN_BLOCK_DURATION = Duration.ofMinutes(15);

    /** 로그인 시도 기록 보관 기간 — 접속 주소가 들어 있어 오래 두지 않는다. 지우면 이어서 틀린 횟수도 처음부터 센다. docs/99 C "로그인 시도 제한" */
    public static final Duration LOGIN_ATTEMPT_RETENTION = Duration.ofHours(24);

    /** 가입 이메일 인증 링크 유효 시간 — 주최자 쪽 가입도 같다. docs/01 "로그인 유지와 링크 유효 시간", docs/99 C "가입 이메일 인증 링크" */
    public static final Duration EMAIL_VERIFICATION_LINK_VALIDITY = Duration.ofHours(24);

    /** 제때 인증하지 않은 가입을 지우는 작업의 간격 — 다시 가입하려는 사람이 오래 기다리지 않게 자주 돈다. docs/99 C "인증하지 않은 가입 삭제" */
    public static final Duration UNVERIFIED_SIGN_UP_PURGE_INTERVAL = Duration.ofMinutes(10);

    /** 비밀번호 재설정 링크 유효 시간 — 링크 하나로 비밀번호가 바뀌므로 짧게 둔다. docs/01 "로그인 유지와 링크 유효 시간", docs/99 C "비밀번호 재설정 링크" */
    public static final Duration PASSWORD_RESET_LINK_VALIDITY = Duration.ofHours(1);

    /**
     * 같은 계정에 인증 메일이나 비밀번호 재설정 메일을 다시 보내기까지의 최소 간격. 남의 이메일을 되풀이해 넣어 메일을 쏟아붓거나, 막 받은 링크를 무효로 만드는
     * 일을 막는다. docs/01 "로그인 유지와 링크 유효 시간", docs/99 C "인증 · 재설정 메일 다시 보내기"
     */
    public static final Duration ACCOUNT_LINK_MAIL_INTERVAL = Duration.ofMinutes(1);

    /** 운영자 초대 유효 기간 — 다시 초대하면 그때부터 다시 센다. docs/01 "로그인 유지와 링크 유효 시간", docs/99 C "운영자 초대" */
    public static final Duration STAFF_INVITATION_VALIDITY = Duration.ofDays(7);

    /** 관리자 처리 목록의 주최자 신청 강조 — 심사 목표일까지 남은 영업일이 이 수 이하면 강조한다(지난 신청 포함). docs/99 C "주최자 신청 강조" */
    public static final BusinessDays ORGANIZER_REVIEW_DEADLINE_APPROACHING_WITHIN = BusinessDays.of(1);

    /**
     * 조기예매 "마감 임박"(기간) — 끝 순간에서 72시간 전부터. 날짜로 세지 않는다(3/20 18:00에 끝나면 3/17 18:00부터). 수량과 기간 중 더 급한 쪽을
     * 따른다. docs/05 "임박 표시", docs/99 C "조기예매 '끝나기 3일 전'"
     */
    public static final Duration EARLY_BIRD_ENDING_SOON = Duration.ofHours(72);

    // ── docs/99 C "처리 주기 · 강조 기준"

    /**
     * 행사 상태 자동 전환 작업의 주기(분). 매 분 0초에 돈다. 예매 오픈 시각을 분 단위로 정하므로 정한 시각에 바로 열린다. 관객이
     * 예매할 수 있는지는 저장된 상태가 아니라 그 순간의 시각으로 판정하므로({@code Event#statusAt}) 작업이 늦어도 예매가 늦게 열리지는 않는다.
     */
    public static final int EVENT_STATUS_TRANSITION_INTERVAL_MINUTES = 1;

    /** 상태 자동 전환 뒤 오픈 알림을 보내기까지(초). 막 열린 행사의 신청자가 같은 분에 받는다. */
    public static final int OPEN_ALERT_DELAY_SECONDS = 5;

    /**
     * 시간이 끝난 선점을 정리하는 작업의 주기(분). 행사 상태 자동 전환과 같다. 사라진 관객의 자리는 늦어도 이만큼 뒤에 빈자리로 보인다.
     * 그 사이에도 관객의 요청은 시각으로 판정하고, 자리가 모자라면 시간이 끝난 선점부터 풀어 다시 잡으므로 예매가 막히지는 않는다.
     */
    public static final int SEAT_HOLD_EXPIRY_INTERVAL_MINUTES = 1;

    /** 승인 결과를 모르는 결제를 맞추는 작업의 주기(분). 결과를 알 때까지 되풀이한다 — 돈이 걸려 있어 횟수를 정해 포기하지 않는다. */
    public static final int PAYMENT_RECONCILIATION_INTERVAL_MINUTES = 1;

    /** 승인을 요청하고 이만큼 지난 결제부터 맞춘다. 결제 업체의 답을 기다리는 시간(30초)보다 길어야 도는 중인 승인과 겹치지 않는다. */
    public static final Duration PAYMENT_RECONCILIATION_DELAY = Duration.ofMinutes(1);

    /**
     * 결제 업체가 "아직 승인되지 않음"이나 "없는 결제"라고 답할 때, 승인을 요청하고 이만큼 지났으면 실패로 끝낸다. 토스의 인증은 10분
     * 동안만 승인할 수 있어 그 뒤에는 승인되지 않는다.
     */
    public static final Duration PAYMENT_APPROVAL_WINDOW = Duration.ofMinutes(10);

    /** 입장 현황의 시간대별 추이에서 막대 하나의 길이. 디자인이 30분이다. 집계는 분으로 쌓아 나중에 바꿔도 지난 행사까지 맞는다. */
    public static final Duration ENTRY_TIMELINE_INTERVAL = Duration.ofMinutes(30);

    /** 끝나지 않은 환불을 다시 요청하는 작업의 주기(분). 결제 맞추기와 같다. 돌려줄 돈이라 끝날 때까지 되풀이한다. */
    public static final int REFUND_RETRY_INTERVAL_MINUTES = 1;

    /** 결제 업체가 환불을 거절하면 1분, 2분, 4분… 간격을 늘리되 이보다 길게 쉬지 않는다. */
    public static final Duration LONGEST_REFUND_RETRY_DELAY = Duration.ofHours(1);

    /** QR 재발행 신청은 다음 관람일이 이만큼 남았을 때부터 처리 목록에서 강조한다. 주말을 끼고도 공연 전에 처리할 수 있다. */
    public static final int QR_REISSUE_URGENT_DAYS = 3;

    /** 연기 · 장소 변경 신청은 바뀌는 회차가 이만큼 남았을 때부터 처리 목록에서 강조한다. 관객이 옛 날짜로 움직이기 전에 알려야 한다. */
    public static final int EVENT_CHANGE_URGENT_DAYS = 7;

    /** 신고는 다음 관람일이 이만큼 남았을 때부터 처리 목록에서 강조한다. QR 재발행과 같다. */
    public static final int EVENT_REPORT_URGENT_DAYS = 3;

    /** 관리자의 사용자 찾기가 세는 최근 신고의 기간(일). 되풀이되는 허위 신고를 가린다. */
    public static final int RECENT_REPORT_DAYS = 30;

    private TimePolicy() {
    }
}
