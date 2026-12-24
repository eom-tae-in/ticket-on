-- 입장 집계 (#95)
-- 근거: docs/10 "검표 기록 보관", docs/11 "입장 현황", docs/14 "보존 기간이 층마다 다릅니다"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 입장 기록을 지우기 직전에 회차마다 한 줄을 확정한다. 줄이 있으면 원본이 지워진 회차다. 누구의 표인지는 남기지 않고 영구히 둔다.
CREATE TABLE session_entry_statistics (
    session_id             BIGINT  NOT NULL,
    event_id               BIGINT  NOT NULL,
    booked_entered_count   INTEGER NOT NULL,
    invited_entered_count  INTEGER NOT NULL,
    ticketless_entry_count INTEGER NOT NULL,
    ticketless_head_count  INTEGER NOT NULL,
    CONSTRAINT session_entry_statistics_pk PRIMARY KEY (session_id),
    CONSTRAINT session_entry_statistics_session_fk FOREIGN KEY (event_id, session_id)
        REFERENCES event_session (event_id, id)
);

-- 회차 x 입구 x 분. 화면의 시간 간격을 나중에 바꿀 수 있게 분으로 쌓는다.
-- entered_count는 처음 들어간 티켓만 센다 — 재입장과 강제 통과는 입장한 사람 수를 늘리지 않는다.
CREATE TABLE entrance_entry_statistics (
    session_id     BIGINT      NOT NULL,
    entrance_id    BIGINT      NOT NULL,
    entered_minute TIMESTAMPTZ NOT NULL,
    entered_count  INTEGER     NOT NULL,
    forced_count   INTEGER     NOT NULL,
    CONSTRAINT entrance_entry_statistics_pk PRIMARY KEY (session_id, entrance_id, entered_minute),
    CONSTRAINT entrance_entry_statistics_session_fk FOREIGN KEY (session_id)
        REFERENCES session_entry_statistics (session_id),
    CONSTRAINT entrance_entry_statistics_entrance_fk FOREIGN KEY (entrance_id)
        REFERENCES event_entrance (id)
);
