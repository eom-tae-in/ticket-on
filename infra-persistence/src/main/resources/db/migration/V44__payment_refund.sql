-- 결제 업체에 보낼 환불 (#79)
-- 근거: docs/08 "관객이 직접, 자동 환불", docs/99 E "취소 · 환불"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 환불 한 줄(도메인 PaymentRefund) — 티켓을 취소하는 트랜잭션에서 함께 넣고, 결제 업체가 돌려줄 때까지 다시 요청한다. 지우지 않는다.
-- booking_id: 돌려줄 결제의 예매 건. 여러 예매 건을 한 번에 취소하면 예매 건마다 한 줄이다.
-- next_attempt_at: 되풀이하는 작업이 이 시각부터 다시 요청한다.
-- rejection_count · last_rejection: 결제 업체가 거절한 횟수와 마지막 까닭. 멱등 키가 횟수를 담는다.
CREATE TABLE payment_refund (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY,
    booking_id      BIGINT       NOT NULL,
    amount          BIGINT       NOT NULL,
    reason          VARCHAR(50)  NOT NULL,
    requested_at    TIMESTAMPTZ  NOT NULL,
    next_attempt_at TIMESTAMPTZ  NOT NULL,
    rejection_count INTEGER      NOT NULL,
    last_rejection  VARCHAR(700),
    completed_at    TIMESTAMPTZ,
    CONSTRAINT payment_refund_pk PRIMARY KEY (id),
    CONSTRAINT payment_refund_booking_fk FOREIGN KEY (booking_id)
        REFERENCES booking (id),
    CONSTRAINT payment_refund_amount_ck CHECK (amount >= 1),
    CONSTRAINT payment_refund_rejection_ck CHECK (rejection_count >= 0 AND (rejection_count > 0) = (last_rejection IS NOT NULL))
);

CREATE INDEX payment_refund_booking_ix ON payment_refund (booking_id);

-- 다시 요청할 환불.
CREATE INDEX payment_refund_open_ix ON payment_refund (next_attempt_at)
    WHERE completed_at IS NULL;
