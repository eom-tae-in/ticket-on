-- 티켓 없는 입장 기록 (#94)
-- 근거: docs/10 "그래도 못 찾으면 — 현장 판단", "검표 기록 보관"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 붙일 티켓이 없어 회차에 남긴다. 관객 이름을 적는 칸은 두지 않는다. 행사가 끝나고 30일 뒤 지운다.
CREATE TABLE ticketless_entry (
    id               BIGINT      GENERATED ALWAYS AS IDENTITY,
    event_id         BIGINT      NOT NULL,
    session_id       BIGINT      NOT NULL,
    entrance_id      BIGINT      NOT NULL,
    entered_at       TIMESTAMPTZ NOT NULL,
    head_count       INTEGER     NOT NULL,
    reason           VARCHAR(20) NOT NULL,
    reason_detail    TEXT,
    staff_account_id BIGINT      NOT NULL,
    CONSTRAINT ticketless_entry_pk PRIMARY KEY (id),
    CONSTRAINT ticketless_entry_session_fk FOREIGN KEY (event_id, session_id)
        REFERENCES event_session (event_id, id),
    CONSTRAINT ticketless_entry_entrance_fk FOREIGN KEY (entrance_id)
        REFERENCES event_entrance (id),
    CONSTRAINT ticketless_entry_staff_account_fk FOREIGN KEY (staff_account_id)
        REFERENCES staff_account (id),
    CONSTRAINT ticketless_entry_head_count_ck CHECK (head_count >= 1),
    CONSTRAINT ticketless_entry_reason_ck CHECK (reason IN ('PHONE_OFF', 'NOT_FOUND', 'OTHER')),
    CONSTRAINT ticketless_entry_reason_detail_ck CHECK ((reason = 'OTHER') = (reason_detail IS NOT NULL))
);

CREATE INDEX ticketless_entry_event_ix ON ticketless_entry (event_id, entered_at);
