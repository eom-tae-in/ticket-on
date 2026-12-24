-- 예매 건 · 예매한 티켓 · 예매할 때 받은 확인 (#73)
-- 근거: docs/06 "결제창을 열기 전에 예매 건을 먼저 만듭니다", "예매 건의 결제 상태", docs/01 "약관과 동의 — 예매 시", docs/07 "예매번호는 추측할
--       수 없어야 합니다", docs/11 "통계 — 연령대"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.
--
-- 결제를 요청할 때마다 한 줄이다. 다시 결제하면 앞의 줄은 FAILED로 끝나고 새 줄이 생긴다 — 주문 id가 결제 시도마다 하나다.
-- 지우지 않는다: 실패한 예매 건도 남는다.
-- 잠금 순서: 선점 줄(V35) → 예매 건 줄 → 재고 줄 → 쿠폰 줄.

-- 예매 건 한 줄(도메인 Booking). 값은 도메인 enum 이름 그대로다.
-- booking_number: 추측할 수 없는 숫자 12자리. 티켓 번호의 앞부분이고 결제 업체에 넘기는 주문 id다.
-- age_group: 예매한 사람의 연령대 — 회차 날짜의 만 나이로 정한 구간만 남기고 생년월일은 복사하지 않는다.
-- failure_code · failure_message: 결제가 끝나지 않은 까닭. FAILED에만 있다.
-- 금액은 예매한 티켓(booking_ticket)의 합계라 따로 적지 않는다.
CREATE TABLE booking (
    id                  BIGINT       GENERATED ALWAYS AS IDENTITY,
    booking_number      VARCHAR(12)  NOT NULL,
    event_id            BIGINT       NOT NULL,
    audience_account_id BIGINT       NOT NULL,
    seat_hold_id        BIGINT       NOT NULL,
    bundle_product_id   BIGINT,
    age_group           VARCHAR(20)  NOT NULL,
    requested_at        TIMESTAMPTZ  NOT NULL,
    status              VARCHAR(20)  NOT NULL,
    failure_code        VARCHAR(100),
    failure_message     VARCHAR(500),
    CONSTRAINT booking_pk PRIMARY KEY (id),
    CONSTRAINT booking_number_uk UNIQUE (booking_number),
    -- 예매한 티켓이 같은 행사의 예매 건을 가리키는지 표가 볼 수 있게
    CONSTRAINT booking_event_id_uk UNIQUE (event_id, id),
    CONSTRAINT booking_event_fk FOREIGN KEY (event_id)
        REFERENCES event (id),
    CONSTRAINT booking_audience_account_fk FOREIGN KEY (audience_account_id)
        REFERENCES audience_account (id),
    CONSTRAINT booking_seat_hold_fk FOREIGN KEY (event_id, seat_hold_id)
        REFERENCES seat_hold (event_id, id),
    CONSTRAINT booking_bundle_product_fk FOREIGN KEY (event_id, bundle_product_id)
        REFERENCES bundle_product (event_id, id),
    CONSTRAINT booking_age_group_ck CHECK (age_group IN ('TEENS', 'TWENTIES', 'THIRTIES', 'FORTIES', 'FIFTIES_AND_OVER')),
    CONSTRAINT booking_status_ck CHECK (status IN ('AWAITING_PAYMENT', 'PAID', 'FAILED', 'NEEDS_CONFIRMATION')),
    CONSTRAINT booking_failure_ck CHECK (
        (status = 'FAILED') = (failure_code IS NOT NULL) AND (failure_code IS NULL) = (failure_message IS NULL))
);

-- 한 선점에서 끝나지 않은 결제는 하나다 — 두 결제창에서 따로 승인되지 않는다.
CREATE UNIQUE INDEX booking_one_unsettled_ux ON booking (seat_hold_id)
    WHERE status IN ('AWAITING_PAYMENT', 'NEEDS_CONFIRMATION');

-- 관객의 예매 내역과 1인 총 매수.
CREATE INDEX booking_audience_account_ix ON booking (audience_account_id, event_id);

-- 예매한 티켓 한 줄 — 어느 자리를 얼마에(도메인 BookedTicket). 승인되면 같은 순번의 티켓(V30)이 생긴다. 할인 종류는 V30과 같다.
CREATE TABLE booking_ticket (
    booking_id      BIGINT      NOT NULL,
    sequence        INTEGER     NOT NULL,
    event_id        BIGINT      NOT NULL,
    zone_id         BIGINT      NOT NULL,
    seat_id         BIGINT,
    base_price      BIGINT      NOT NULL,
    discount_kind   VARCHAR(20) NOT NULL,
    discount_amount BIGINT      NOT NULL,
    CONSTRAINT booking_ticket_pk PRIMARY KEY (booking_id, sequence),
    CONSTRAINT booking_ticket_booking_fk FOREIGN KEY (event_id, booking_id)
        REFERENCES booking (event_id, id),
    CONSTRAINT booking_ticket_zone_fk FOREIGN KEY (event_id, zone_id)
        REFERENCES event_zone (event_id, id),
    CONSTRAINT booking_ticket_seat_fk FOREIGN KEY (event_id, seat_id)
        REFERENCES event_seat (event_id, id),
    CONSTRAINT booking_ticket_sequence_ck CHECK (sequence >= 1),
    CONSTRAINT booking_ticket_discount_kind_ck CHECK (discount_kind IN ('NONE', 'EARLY_BIRD', 'COUPON')),
    CONSTRAINT booking_ticket_price_ck CHECK (base_price >= 1 AND discount_amount >= 0 AND discount_amount <= base_price)
);

-- 예매한 티켓이 가리키는 회차와 산 때의 회차 가격 — 하나, 묶음권이면 날짜마다 하나씩(날짜 순).
CREATE TABLE booking_ticket_session (
    booking_id BIGINT  NOT NULL,
    sequence   INTEGER NOT NULL,
    position   INTEGER NOT NULL,
    event_id   BIGINT  NOT NULL,
    session_id BIGINT  NOT NULL,
    price      BIGINT  NOT NULL,
    CONSTRAINT booking_ticket_session_pk PRIMARY KEY (booking_id, sequence, position),
    CONSTRAINT booking_ticket_session_ticket_fk FOREIGN KEY (booking_id, sequence)
        REFERENCES booking_ticket (booking_id, sequence),
    CONSTRAINT booking_ticket_session_session_fk FOREIGN KEY (event_id, session_id)
        REFERENCES event_session (event_id, id),
    CONSTRAINT booking_ticket_session_position_ck CHECK (position >= 1),
    CONSTRAINT booking_ticket_session_price_ck CHECK (price >= 1)
);

-- 예매할 때 받은 확인 한 줄 — 항목마다 따로 받는다. 분쟁 때 고지했다는 근거다. 값은 도메인 BookingConsentItem 이름 그대로다.
CREATE TABLE booking_consent (
    booking_id BIGINT      NOT NULL,
    item       VARCHAR(30) NOT NULL,
    agreed_at  TIMESTAMPTZ NOT NULL,
    CONSTRAINT booking_consent_pk PRIMARY KEY (booking_id, item),
    CONSTRAINT booking_consent_booking_fk FOREIGN KEY (booking_id)
        REFERENCES booking (id),
    CONSTRAINT booking_consent_item_ck CHECK (
        item IN ('CANCELLATION_POLICY', 'AGE_RESTRICTION', 'RESTRICTED_VIEW_SEAT', 'WHEELCHAIR_SEAT'))
);

-- 쿠폰을 쓴 예매 건(V28이 비워 둔 외래 키).
ALTER TABLE coupon_use ADD CONSTRAINT coupon_use_booking_fk FOREIGN KEY (booking_id)
    REFERENCES booking (id);

-- 결제창을 연 채 시간이 끝난 선점을 찾는다.
CREATE INDEX seat_hold_payment_expiry_ix ON seat_hold (expires_at)
    WHERE status = 'ACTIVE' AND timer_stage = 'PAYMENT';
