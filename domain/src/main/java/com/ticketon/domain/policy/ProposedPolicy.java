package com.ticketon.domain.policy;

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

    /**
     * 확인 필요 (#135) — 시간이 끝난 선점을 정리하는 작업의 주기(분). 행사 상태 자동 전환과 같다. 사라진 관객의 자리는 늦어도 이만큼 뒤에 빈자리로 보인다.
     * 그 사이에도 관객의 요청은 시각으로 판정하고, 자리가 모자라면 시간이 끝난 선점부터 풀어 다시 잡으므로 예매가 막히지는 않는다.
     */
    public static final int SEAT_HOLD_EXPIRY_INTERVAL_MINUTES = 1;

    private ProposedPolicy() {
    }
}
