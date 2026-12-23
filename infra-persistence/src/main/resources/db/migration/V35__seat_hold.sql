-- 선점 — 결제 전까지 좌석(또는 구역과 수량) · 조기예매 몫 · 가격을 잠근다 (#71)
-- 근거: docs/06 "좌석 선점"(선점이 잠그는 것 셋 · 타이머 두 개), docs/14 "선점", docs/05 "31번째 사람", docs/99 E "좌석 선점"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.
--
-- 자리 자체는 재고가 잡는다 — 지정석은 seat_stock.hold_id, 수량형은 quantity_zone_stock.held_count(V29). 선점을 고치는 흐름이 같은 트랜잭션에서
--   함께 바꾼다.
-- 잠금 순서: 관객 계정 줄 · 행사 줄의 외래 키 확인 잠금(둘 다 새로 시작할 때만) → 선점 줄 → 재고 줄(회차 → 좌석 · 구역 id 순) → 조기예매 줄.
-- 끝난 선점(REPLACED · EXPIRED)은 줄만 남는다 — 그 화면의 다음 요청에 왜 풀렸는지 알려 준다. 담긴 티켓 · 남은 몫 줄은 지운다.

-- 선점 한 건 — 관객 · 행사 · 상태와 타이머(도메인 SeatHold · SeatHoldTimer). 값은 도메인 enum 이름 그대로다.
-- bundle_product_id: 묶음권이면 그 상품. expires_at: 지금 세는 타이머의 마감 시각.
-- selection_time_left_millis: 결제 단계일 때만 — 결제창을 열기 직전 남아 있던 좌석 선택 시간. 결제에 실패하면 이만큼 되살린다.
CREATE TABLE seat_hold (
    id                         BIGINT      GENERATED ALWAYS AS IDENTITY,
    event_id                   BIGINT      NOT NULL,
    audience_account_id        BIGINT      NOT NULL,
    bundle_product_id          BIGINT,
    status                     VARCHAR(20) NOT NULL,
    timer_stage                VARCHAR(20) NOT NULL,
    expires_at                 TIMESTAMPTZ NOT NULL,
    selection_time_left_millis BIGINT,
    CONSTRAINT seat_hold_pk PRIMARY KEY (id),
    CONSTRAINT seat_hold_event_fk FOREIGN KEY (event_id)
        REFERENCES event (id),
    CONSTRAINT seat_hold_audience_account_fk FOREIGN KEY (audience_account_id)
        REFERENCES audience_account (id),
    CONSTRAINT seat_hold_bundle_product_fk FOREIGN KEY (bundle_product_id)
        REFERENCES bundle_product (id),
    -- 딸린 줄과 재고가 같은 행사의 선점을 가리키는지 표가 볼 수 있게
    CONSTRAINT seat_hold_event_id_uk UNIQUE (event_id, id),
    CONSTRAINT seat_hold_status_ck CHECK (status IN ('ACTIVE', 'REPLACED', 'EXPIRED')),
    CONSTRAINT seat_hold_timer_stage_ck CHECK (timer_stage IN ('SEAT_SELECTION', 'PAYMENT')),
    CONSTRAINT seat_hold_selection_time_left_ck CHECK (
        (timer_stage = 'PAYMENT') = (selection_time_left_millis IS NOT NULL)
        AND (selection_time_left_millis IS NULL OR selection_time_left_millis > 0))
);

-- 관객은 한 행사에서 선점을 하나만 갖는다 — 창을 여럿 띄워 1회 선택 매수를 넘기지 못한다.
CREATE UNIQUE INDEX seat_hold_one_active_uk ON seat_hold (event_id, audience_account_id)
    WHERE status = 'ACTIVE';

-- 시간이 끝난 선점을 찾는다 — 결제창을 연 뒤의 선점은 정리하지 않는다.
CREATE INDEX seat_hold_expiry_ix ON seat_hold (expires_at)
    WHERE status = 'ACTIVE' AND timer_stage = 'SEAT_SELECTION';

-- 고른 회차 — 하나, 묶음권이면 날짜마다 하나씩.
CREATE TABLE seat_hold_session (
    hold_id    BIGINT NOT NULL,
    session_id BIGINT NOT NULL,
    event_id   BIGINT NOT NULL,
    CONSTRAINT seat_hold_session_pk PRIMARY KEY (hold_id, session_id),
    CONSTRAINT seat_hold_session_hold_fk FOREIGN KEY (event_id, hold_id)
        REFERENCES seat_hold (event_id, id),
    CONSTRAINT seat_hold_session_session_fk FOREIGN KEY (event_id, session_id)
        REFERENCES event_session (event_id, id)
);

-- 담긴 티켓 — 장마다 자리와 잠근 가격(도메인 HeldTicket). 몫이 모자라면 장마다 금액이 다르다.
-- seat_id: 지정석이면 좌석. 수량형 · 묶음권이면 NULL. base_price: 담은 순간의 기본 가격(회차 가격 또는 묶음권 가격).
-- early_bird_id · discount_kind · discount_value: 받은 조기예매 몫과 잡은 순간의 할인. 정가면 모두 NULL.
-- regular_price_confirmation: 정가로 진행할지 물었는지.
CREATE TABLE seat_hold_ticket (
    hold_id                    BIGINT      NOT NULL,
    sequence_number            INTEGER     NOT NULL,
    event_id                   BIGINT      NOT NULL,
    zone_id                    BIGINT      NOT NULL,
    seat_id                    BIGINT,
    base_price                 BIGINT      NOT NULL,
    early_bird_id              BIGINT,
    discount_kind              VARCHAR(20),
    discount_value             BIGINT,
    regular_price_confirmation VARCHAR(20) NOT NULL,
    CONSTRAINT seat_hold_ticket_pk PRIMARY KEY (hold_id, sequence_number),
    CONSTRAINT seat_hold_ticket_hold_fk FOREIGN KEY (event_id, hold_id)
        REFERENCES seat_hold (event_id, id),
    CONSTRAINT seat_hold_ticket_zone_fk FOREIGN KEY (event_id, zone_id)
        REFERENCES event_zone (event_id, id),
    CONSTRAINT seat_hold_ticket_seat_fk FOREIGN KEY (event_id, seat_id)
        REFERENCES event_seat (event_id, id),
    CONSTRAINT seat_hold_ticket_early_bird_fk FOREIGN KEY (event_id, early_bird_id)
        REFERENCES early_bird (event_id, id),
    CONSTRAINT seat_hold_ticket_seat_uk UNIQUE (hold_id, seat_id),
    CONSTRAINT seat_hold_ticket_sequence_number_ck CHECK (sequence_number >= 0),
    CONSTRAINT seat_hold_ticket_base_price_ck CHECK (base_price >= 1),
    CONSTRAINT seat_hold_ticket_discount_ck CHECK (
        (early_bird_id IS NULL) = (discount_kind IS NULL) AND (early_bird_id IS NULL) = (discount_value IS NULL)),
    CONSTRAINT seat_hold_ticket_discount_kind_ck CHECK (discount_kind IS NULL OR discount_kind IN ('FIXED_AMOUNT', 'RATE')),
    CONSTRAINT seat_hold_ticket_confirmation_ck CHECK (
        regular_price_confirmation IN ('NOT_NEEDED', 'AWAITING', 'CONFIRMED')
        AND (early_bird_id IS NULL OR regular_price_confirmation = 'NOT_NEEDED'))
);

-- 놓은 티켓이 받았던 조기예매 몫 — 이 선점이 다음에 담는 티켓이 이어받는다. 조기예매의 사용 수는 줄지 않는다.
CREATE TABLE seat_hold_spare_early_bird (
    hold_id         BIGINT      NOT NULL,
    sequence_number INTEGER     NOT NULL,
    event_id        BIGINT      NOT NULL,
    early_bird_id   BIGINT      NOT NULL,
    discount_kind   VARCHAR(20) NOT NULL,
    discount_value  BIGINT      NOT NULL,
    CONSTRAINT seat_hold_spare_early_bird_pk PRIMARY KEY (hold_id, sequence_number),
    CONSTRAINT seat_hold_spare_early_bird_hold_fk FOREIGN KEY (event_id, hold_id)
        REFERENCES seat_hold (event_id, id),
    CONSTRAINT seat_hold_spare_early_bird_early_bird_fk FOREIGN KEY (event_id, early_bird_id)
        REFERENCES early_bird (event_id, id),
    CONSTRAINT seat_hold_spare_early_bird_sequence_number_ck CHECK (sequence_number >= 0),
    CONSTRAINT seat_hold_spare_early_bird_discount_kind_ck CHECK (discount_kind IN ('FIXED_AMOUNT', 'RATE'))
);

-- 선점 중인 좌석은 같은 행사의 선점을 가리킨다(V29가 미뤄 둔 외래 키).
ALTER TABLE seat_stock ADD CONSTRAINT seat_stock_hold_fk FOREIGN KEY (event_id, hold_id)
    REFERENCES seat_hold (event_id, id);
