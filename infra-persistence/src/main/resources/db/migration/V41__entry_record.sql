-- 입장 기록 (#91)
-- 근거: docs/14 "입장은 기록으로 쌓입니다", docs/10 "검표 기록 보관"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 한 줄 = 한 번 들어감. 재입장과 강제 통과는 줄이 더 생긴다. 고치지 않는다.
-- 보관: 개인 동선이라 행사가 끝나고 30일 뒤 지운다. 티켓에 "입장했음" 같은 요약을 남기지 않는다.
CREATE TABLE entry_record (
    id          BIGINT      GENERATED ALWAYS AS IDENTITY,
    event_id    BIGINT      NOT NULL,
    ticket_id   BIGINT      NOT NULL,
    session_id  BIGINT      NOT NULL,
    entrance_id BIGINT      NOT NULL,
    entered_at  TIMESTAMPTZ NOT NULL,
    method      VARCHAR(20) NOT NULL,
    forced      BOOLEAN     NOT NULL,
    CONSTRAINT entry_record_pk PRIMARY KEY (id),
    CONSTRAINT entry_record_ticket_fk FOREIGN KEY (event_id, ticket_id)
        REFERENCES ticket (event_id, id),
    CONSTRAINT entry_record_ticket_session_fk FOREIGN KEY (ticket_id, session_id)
        REFERENCES ticket_session (ticket_id, session_id),
    CONSTRAINT entry_record_entrance_fk FOREIGN KEY (entrance_id)
        REFERENCES event_entrance (id),
    CONSTRAINT entry_record_method_ck CHECK (method IN ('QR', 'MANUAL_SEARCH'))
);

CREATE INDEX entry_record_ticket_ix ON entry_record (ticket_id, session_id);
CREATE INDEX entry_record_session_ix ON entry_record (session_id, entered_at);
CREATE INDEX entry_record_event_ix ON entry_record (event_id);
