-- 예매 오픈 알림 신청 (#60)
-- 근거: docs/06 "오픈 전에도 행사 페이지는 공개", docs/12 "관객 대상 — 예매 오픈 알림", docs/04 "행사 삭제"

-- 한 줄 = 관객 한 명이 행사 하나의 오픈 알림을 신청한 것. 해제하면 줄을 지운다.
-- sent_at은 예매가 열렸거나 행사가 없어졌다고 알린 시각이다. 채워지면 관객의 신청 목록에서 빠진다.
-- 보낼 것은 sent_at이 빈 줄 가운데 행사가 열렸거나 취소 · 삭제된 것이다. 보내는 작업이 멈췄다 돌아도 빠지지 않는다.
-- 보관: 계정과 같다. 탈퇴하면 지운다.
CREATE TABLE event_open_alert (
    event_id            BIGINT      NOT NULL,
    audience_account_id BIGINT      NOT NULL,
    requested_at        TIMESTAMPTZ NOT NULL,
    sent_at             TIMESTAMPTZ,
    CONSTRAINT event_open_alert_pk PRIMARY KEY (event_id, audience_account_id),
    CONSTRAINT event_open_alert_event_fk FOREIGN KEY (event_id) REFERENCES event (id),
    CONSTRAINT event_open_alert_audience_fk FOREIGN KEY (audience_account_id) REFERENCES audience_account (id)
);

CREATE INDEX event_open_alert_audience_ix ON event_open_alert (audience_account_id);
CREATE INDEX event_open_alert_pending_ix ON event_open_alert (event_id) WHERE sent_at IS NULL;
