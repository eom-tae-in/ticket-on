package com.ticketon.domain.policy;

import java.time.Duration;

/**
 * '확인 필요' 구역 — 문서에 없어 제안값으로 둔 기본값·기술값을 정해질 때까지 두는 곳.
 * <p>
 * 앞서 여기 있던 값은 모두 정해져 {@link TimePolicy}·{@link QuantityPolicy}·{@link RecordRetentionPolicy}로 옮겼고, 숫자가 아닌
 * 제안(오류 문구, 계산 방식 등)도 docs/99 C·D·E에 정해졌다.
 * <p>
 * 새 제안값이 생기면 여기 두고 설명 첫머리에 "확인 필요 (#이슈 번호)"와 근거를 적는다. 정해지면 docs/99에 기록하고 맞는 곳으로 옮긴 뒤 여기서 지운다.
 */
public final class ProposedPolicy {

    /**
     * 확인 필요 (#135) — 행사 상태 자동 전환 작업의 주기(분). 매 분 0초에 돈다. 예매 오픈 시각을 분 단위로 정하므로 정한 시각에 바로 열린다. 관객이
     * 예매할 수 있는지는 저장된 상태가 아니라 그 순간의 시각으로 판정하므로({@code Event#statusAt}) 작업이 늦어도 예매가 늦게 열리지는 않는다.
     */
    public static final int EVENT_STATUS_TRANSITION_INTERVAL_MINUTES = 1;

    /** 확인 필요 (#135) — 상태 자동 전환 뒤 오픈 알림을 보내기까지(초). 막 열린 행사의 신청자가 같은 분에 받는다. */
    public static final int OPEN_ALERT_DELAY_SECONDS = 5;

    /**
     * 확인 필요 (#135) — 시간이 끝난 선점을 정리하는 작업의 주기(분). 행사 상태 자동 전환과 같다. 사라진 관객의 자리는 늦어도 이만큼 뒤에 빈자리로 보인다.
     * 그 사이에도 관객의 요청은 시각으로 판정하고, 자리가 모자라면 시간이 끝난 선점부터 풀어 다시 잡으므로 예매가 막히지는 않는다.
     */
    public static final int SEAT_HOLD_EXPIRY_INTERVAL_MINUTES = 1;

    /** 확인 필요 (#135) — 승인 결과를 모르는 결제를 맞추는 작업의 주기(분). 결과를 알 때까지 되풀이한다 — 돈이 걸려 있어 횟수를 정해 포기하지 않는다. */
    public static final int PAYMENT_RECONCILIATION_INTERVAL_MINUTES = 1;

    /** 확인 필요 (#135) — 승인을 요청하고 이만큼 지난 결제부터 맞춘다. 결제 업체의 답을 기다리는 시간(30초)보다 길어야 도는 중인 승인과 겹치지 않는다. */
    public static final Duration PAYMENT_RECONCILIATION_DELAY = Duration.ofMinutes(1);

    /**
     * 확인 필요 (#135) — 결제 업체가 "아직 승인되지 않음"이나 "없는 결제"라고 답할 때, 승인을 요청하고 이만큼 지났으면 실패로 끝낸다. 토스의 인증은 10분
     * 동안만 승인할 수 있어 그 뒤에는 승인되지 않는다.
     */
    public static final Duration PAYMENT_APPROVAL_WINDOW = Duration.ofMinutes(10);

    /** 확인 필요 (#135) — [티켓 없이 입장 처리] 한 번에 적는 가장 많은 인원. 단체 버스 두 대가 함께 와도 한 번에 적힌다. 잘못 누른 큰 수를 막는다. */
    public static final int TICKETLESS_ENTRY_MAX_HEAD_COUNT = 99;

    /** 확인 필요 (#135) — 티켓 없이 들여보낸 사유를 직접 적는 글자 수. 입장 현황 표 한 칸에 읽히는 길이다. */
    public static final int TICKETLESS_ENTRY_REASON_MAX_LENGTH = 50;

    /** 확인 필요 (#135) — 입장 현황의 시간대별 추이에서 막대 하나의 길이. 디자인이 30분이다. 집계는 분으로 쌓아 나중에 바꿔도 지난 행사까지 맞는다. */
    public static final Duration ENTRY_TIMELINE_INTERVAL = Duration.ofMinutes(30);

    /** 확인 필요 (#135) — 끝나지 않은 환불을 다시 요청하는 작업의 주기(분). 결제 맞추기와 같다. 돌려줄 돈이라 끝날 때까지 되풀이한다. */
    public static final int REFUND_RETRY_INTERVAL_MINUTES = 1;

    /** 확인 필요 (#135) — 결제 업체가 환불을 거절하면 1분, 2분, 4분… 간격을 늘리되 이보다 길게 쉬지 않는다. */
    public static final Duration LONGEST_REFUND_RETRY_DELAY = Duration.ofHours(1);

    /** 확인 필요 (#135) — QR 재발행 신청은 다음 관람일이 이만큼 남았을 때부터 처리 목록에서 강조한다. 주말을 끼고도 공연 전에 처리할 수 있다. */
    public static final int QR_REISSUE_URGENT_DAYS = 3;

    /** 확인 필요 (#135) — 연기 · 장소 변경 신청은 바뀌는 회차가 이만큼 남았을 때부터 처리 목록에서 강조한다. 관객이 옛 날짜로 움직이기 전에 알려야 한다. */
    public static final int EVENT_CHANGE_URGENT_DAYS = 7;

    /** 확인 필요 (#135) — QR 재발행 사유를 직접 적을 때의 최대 글자 수. */
    public static final int QR_REISSUE_REASON_MAXIMUM_LENGTH = 200;

    /** 확인 필요 (#135) — 신고는 다음 관람일이 이만큼 남았을 때부터 처리 목록에서 강조한다. QR 재발행과 같다. */
    public static final int EVENT_REPORT_URGENT_DAYS = 3;

    /** 확인 필요 (#135) — 신고 내용의 최대 글자 수. */
    public static final int EVENT_REPORT_CONTENT_MAXIMUM_LENGTH = 1000;

    /** 확인 필요 (#135) — 관리자가 수정 요청에 적는 내용의 최대 글자 수. */
    public static final int EVENT_CORRECTION_CONTENT_MAXIMUM_LENGTH = 1000;

    /** 확인 필요 (#135) — 관리자가 조치하며 적는 사유(페이지 내리기 · 정지 등)의 최대 글자 수. 받는 사람에게 그대로 전한다. */
    public static final int ADMIN_ACTION_REASON_MAXIMUM_LENGTH = 500;

    /** 확인 필요 (#135) — 관리자의 사용자 찾기가 세는 최근 신고의 기간(일). 되풀이되는 허위 신고를 가린다. */
    public static final int RECENT_REPORT_DAYS = 30;

    /** 확인 필요 (#135) — 관리자 주최자 상세에 보이는 운영진의 최근 조작 수. */
    public static final int ADMIN_RECENT_STAFF_OPERATIONS = 50;

    /** 확인 필요 (#135) — 주최자 정보 제공 요청에 적는 요청한 곳 · 사건번호의 최대 글자 수. */
    public static final int INFORMATION_REQUESTER_MAXIMUM_LENGTH = 100;

    /** 확인 필요 (#135) — 광고 메일 제목의 최대 글자 수. (광고)는 세지 않는다. */
    public static final int MARKETING_MAIL_TITLE_MAXIMUM_LENGTH = 100;

    /** 확인 필요 (#135) — 광고 메일 본문의 최대 글자 수. */
    public static final int MARKETING_MAIL_BODY_MAXIMUM_LENGTH = 5_000;

    /** 확인 필요 (#135) — 광고 메일을 한 번에 보내는 사람 수. 1분마다 이만큼씩 나눠 보내 발송 업체와 서버가 몰리지 않게 한다. */
    public static final int MARKETING_MAIL_BATCH_SIZE = 500;

    /** 확인 필요 (#135) — 마케팅 발송 화면에 보이는 지난 발송 수. */
    public static final int MARKETING_MAIL_RECENT_COUNT = 20;

    private ProposedPolicy() {
    }
}
