-- 공연 전날 리마인더를 보낸 기록 (#82)
-- 근거: docs/12 "전날 리마인더"

-- 한 줄 = 관객 한 명에게 회차 하나를 그 날짜로 알린 것. 같은 날 작업이 두 번 돌아도 한 번만 보낸다.
-- 날짜까지 열쇠에 넣어, 알린 뒤 연기된 회차는 새 날짜로 다시 알린다.
-- 알림 설정을 끈 관객도 남긴다. 그날 낮 12시에 할 일을 마쳤다는 뜻이다.
-- 보관: 부가 기록이라 90일 뒤 지운다(docs/11 "데이터 보관").
CREATE TABLE day_before_reminder (
    session_id          BIGINT      NOT NULL,
    audience_account_id BIGINT      NOT NULL,
    session_date        DATE        NOT NULL,
    sent_at             TIMESTAMPTZ NOT NULL,
    CONSTRAINT day_before_reminder_pk PRIMARY KEY (session_id, audience_account_id, session_date),
    CONSTRAINT day_before_reminder_session_fk FOREIGN KEY (session_id) REFERENCES event_session (id),
    CONSTRAINT day_before_reminder_audience_fk FOREIGN KEY (audience_account_id) REFERENCES audience_account (id)
);

CREATE INDEX day_before_reminder_date_ix ON day_before_reminder (session_date);
CREATE INDEX day_before_reminder_audience_ix ON day_before_reminder (audience_account_id);
