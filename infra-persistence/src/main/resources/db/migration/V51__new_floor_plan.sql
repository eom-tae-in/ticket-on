-- 배치가 다른 장소 변경 — 새 도면과 재배정 (#108 #109)
-- 근거: docs/04 "배치가 다르면 — 첫 회차 전에만 도면을 바꿉니다", docs/14 "장소 변경 재배정표"(행사 + 티켓 + 옛 좌석 · 새 좌석)
-- 규칙: 재배정표는 티켓과 같이 보존한다. 고치거나 지우지 않는다.

-- 새 도면을 그리는 초안 행사. 배치도 편집을 그대로 쓰려고 행사로 두고, 목록과 알림에서는 뺀다.
ALTER TABLE event
    ADD COLUMN plan_draft_of BIGINT,
    ADD CONSTRAINT event_plan_draft_of_fk FOREIGN KEY (plan_draft_of) REFERENCES event (id),
    ADD CONSTRAINT event_plan_draft_of_ck CHECK (plan_draft_of IS NULL OR (plan_draft_of <> id AND status = 'DRAFT'));

CREATE INDEX event_plan_draft_of_ix ON event (plan_draft_of) WHERE plan_draft_of IS NOT NULL;

ALTER TABLE event_change_request
    ADD COLUMN new_plan_event_id BIGINT,
    ADD CONSTRAINT event_change_request_new_plan_fk FOREIGN KEY (new_plan_event_id) REFERENCES event (id),
    ADD CONSTRAINT event_change_request_new_plan_ck CHECK (new_plan_event_id IS NULL OR kind = 'VENUE_CHANGE');

-- 바꾸기 전 도면을 찾는 데 쓴다 — 승인한 시각에 지운 블록이 옛 도면이다.
CREATE INDEX event_change_request_replaced_plan_ix ON event_change_request (event_id, closed_at)
    WHERE status = 'APPROVED' AND new_plan_event_id IS NOT NULL;

-- 주최자가 신청한 재배정 안. 좌석은 초안 도면의 것이다.
CREATE TABLE event_change_request_seat (
    request_id BIGINT NOT NULL,
    ticket_id  BIGINT NOT NULL,
    seat_id    BIGINT NOT NULL,
    CONSTRAINT event_change_request_seat_pk PRIMARY KEY (request_id, ticket_id),
    CONSTRAINT event_change_request_seat_request_fk FOREIGN KEY (request_id) REFERENCES event_change_request (id),
    CONSTRAINT event_change_request_seat_ticket_fk FOREIGN KEY (ticket_id) REFERENCES ticket (id),
    CONSTRAINT event_change_request_seat_seat_fk FOREIGN KEY (seat_id) REFERENCES event_seat (id)
);

-- 재배정표.
CREATE TABLE seat_reassignment (
    request_id  BIGINT NOT NULL,
    ticket_id   BIGINT NOT NULL,
    event_id    BIGINT NOT NULL,
    old_seat_id BIGINT NOT NULL,
    new_seat_id BIGINT NOT NULL,
    CONSTRAINT seat_reassignment_pk PRIMARY KEY (request_id, ticket_id),
    CONSTRAINT seat_reassignment_request_fk FOREIGN KEY (event_id, request_id) REFERENCES event_change_request (event_id, id),
    CONSTRAINT seat_reassignment_ticket_fk FOREIGN KEY (ticket_id) REFERENCES ticket (id),
    CONSTRAINT seat_reassignment_old_seat_fk FOREIGN KEY (event_id, old_seat_id) REFERENCES event_seat (event_id, id),
    CONSTRAINT seat_reassignment_new_seat_fk FOREIGN KEY (event_id, new_seat_id) REFERENCES event_seat (event_id, id)
);

CREATE INDEX seat_reassignment_ticket_ix ON seat_reassignment (ticket_id);
