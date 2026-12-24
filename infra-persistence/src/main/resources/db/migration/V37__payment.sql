-- 결제 승인 · 결제와 환불 내역 (#74)
-- 근거: docs/06 "예매 건의 결제 상태", "응답이 안 오는 결제", docs/08 "돈이 움직일 때마다 영수증이 하나씩"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- payment_key · approval_requested_at: 승인을 요청하기 전에 적는다 — 서버가 도중에 멈춰도 결과를 찾아볼 수 있다. 환불할 때도 결제 열쇠를 쓴다.
-- paid_at: 승인된 시각. 결제 완료에만 있다.
ALTER TABLE booking
    ADD COLUMN payment_key VARCHAR(200),
    ADD COLUMN approval_requested_at TIMESTAMPTZ,
    ADD COLUMN paid_at TIMESTAMPTZ,
    ADD CONSTRAINT booking_payment_key_uk UNIQUE (payment_key),
    ADD CONSTRAINT booking_approval_request_ck CHECK (
        (payment_key IS NULL) = (approval_requested_at IS NULL)
        AND (status NOT IN ('NEEDS_CONFIRMATION', 'PAID') OR payment_key IS NOT NULL)),
    ADD CONSTRAINT booking_paid_at_ck CHECK ((status = 'PAID') = (paid_at IS NOT NULL));

-- 결제를 마친 선점은 COMPLETED로 끝난다.
ALTER TABLE seat_hold DROP CONSTRAINT seat_hold_status_ck;
ALTER TABLE seat_hold ADD CONSTRAINT seat_hold_status_ck CHECK (status IN ('ACTIVE', 'REPLACED', 'EXPIRED', 'COMPLETED'));

-- 결제 · 환불 내역 한 줄(도메인 PaymentHistoryEntry) — 돈이 움직일 때마다 한 줄이다. 고치거나 지우지 않는다. id 순서가 내역의 순서다.
-- cause: 이 줄이 생긴 까닭(도메인 PaymentHistoryCause). cancellation_reason은 취소 환불에만, session_id는 그날 몫과 지연 환급에만 있다.
CREATE TABLE payment_history_entry (
    id                  BIGINT      GENERATED ALWAYS AS IDENTITY,
    booking_id          BIGINT      NOT NULL,
    kind                VARCHAR(20) NOT NULL,
    cause               VARCHAR(20) NOT NULL,
    cancellation_reason VARCHAR(30),
    session_id          BIGINT,
    amount              BIGINT      NOT NULL,
    occurred_at         TIMESTAMPTZ NOT NULL,
    CONSTRAINT payment_history_entry_pk PRIMARY KEY (id),
    CONSTRAINT payment_history_entry_booking_fk FOREIGN KEY (booking_id)
        REFERENCES booking (id),
    CONSTRAINT payment_history_entry_session_fk FOREIGN KEY (session_id)
        REFERENCES event_session (id),
    CONSTRAINT payment_history_entry_kind_ck CHECK (kind IN ('PAYMENT', 'REFUND', 'COMPENSATION', 'DELAY_REFUND')),
    CONSTRAINT payment_history_entry_cause_ck CHECK (
        cause IN ('BOOKING_PAYMENT', 'CHANGE_PAYMENT', 'CANCELLATION', 'BUNDLE_DAY_SHARE', 'PERFORMANCE_DELAY')
        AND (cause = 'CANCELLATION') = (cancellation_reason IS NOT NULL)
        AND (cause IN ('BUNDLE_DAY_SHARE', 'PERFORMANCE_DELAY')) = (session_id IS NOT NULL)),
    CONSTRAINT payment_history_entry_amount_ck CHECK (amount >= 1)
);

CREATE INDEX payment_history_entry_booking_ix ON payment_history_entry (booking_id, id);

-- 예매 결제 줄은 예매 건마다 하나다 — 승인이 두 번 반영되지 않는다.
CREATE UNIQUE INDEX payment_history_entry_booking_payment_ux ON payment_history_entry (booking_id)
    WHERE cause = 'BOOKING_PAYMENT';

-- 그 줄의 대상 티켓 — 티켓 순번 순서(position).
CREATE TABLE payment_history_entry_ticket (
    entry_id  BIGINT  NOT NULL,
    position  INTEGER NOT NULL,
    ticket_id BIGINT  NOT NULL,
    CONSTRAINT payment_history_entry_ticket_pk PRIMARY KEY (entry_id, position),
    CONSTRAINT payment_history_entry_ticket_uk UNIQUE (entry_id, ticket_id),
    CONSTRAINT payment_history_entry_ticket_entry_fk FOREIGN KEY (entry_id)
        REFERENCES payment_history_entry (id),
    CONSTRAINT payment_history_entry_ticket_ticket_fk FOREIGN KEY (ticket_id)
        REFERENCES ticket (id),
    CONSTRAINT payment_history_entry_ticket_position_ck CHECK (position >= 1)
);
