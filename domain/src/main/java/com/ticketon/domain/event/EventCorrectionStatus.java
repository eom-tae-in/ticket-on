package com.ticketon.domain.event;

/** 수정 요청의 상태. 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다. */
public enum EventCorrectionStatus {

    /** 주최자가 고치기를 기다린다. */
    REQUESTED,

    /** 주최자가 [수정 완료]를 눌러 관리자의 확인을 기다린다. */
    FIXED,

    /** 관리자가 고쳐진 것을 확인했다. */
    CONFIRMED,

    /** 덜 고쳐져 새 요청으로 다시 요청했다. */
    REQUESTED_AGAIN;

    /** 아직 끝나지 않았는지. */
    public boolean isOpen() {
        return this == REQUESTED || this == FIXED;
    }
}
