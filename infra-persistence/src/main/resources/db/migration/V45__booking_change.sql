-- 예매 변경 (#81)
-- 근거: docs/08 "예매 변경", docs/99 E "변경 (08)"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 바꿀 티켓은 한 예매 건의 것이어야 한다. 딸린 줄이 그 예매 건의 티켓을 가리키는지는 유스케이스가 본다(티켓의 부모는 예매 건 또는 초대권이다).
ALTER TABLE seat_hold
    ADD COLUMN changed_booking_id BIGINT,
    ADD CONSTRAINT seat_hold_changed_booking_fk FOREIGN KEY (event_id, changed_booking_id)
        REFERENCES booking (event_id, id),
    ADD CONSTRAINT seat_hold_change_ck CHECK (changed_booking_id IS NULL OR bundle_product_id IS NULL);

-- 변경하려고 잡은 선점이 바꿀 티켓(도메인 TicketReplacement) — 관객이 고른 순서.
CREATE TABLE seat_hold_replaced_ticket (
    hold_id   BIGINT  NOT NULL,
    position  INTEGER NOT NULL,
    event_id  BIGINT  NOT NULL,
    ticket_id BIGINT  NOT NULL,
    CONSTRAINT seat_hold_replaced_ticket_pk PRIMARY KEY (hold_id, position),
    CONSTRAINT seat_hold_replaced_ticket_ticket_uk UNIQUE (hold_id, ticket_id),
    CONSTRAINT seat_hold_replaced_ticket_hold_fk FOREIGN KEY (event_id, hold_id)
        REFERENCES seat_hold (event_id, id),
    CONSTRAINT seat_hold_replaced_ticket_ticket_fk FOREIGN KEY (event_id, ticket_id)
        REFERENCES ticket (event_id, id),
    CONSTRAINT seat_hold_replaced_ticket_position_ck CHECK (position >= 1)
);

-- 변경의 새 결제도 booking 한 줄이다 — 결제 업체에 따로 승인받아 주문 id, 결제 열쇠, 상태를 따로 갖는다. 관객의 예매 내역에는 나오지 않는다.
ALTER TABLE booking
    ADD COLUMN changed_booking_id BIGINT,
    ADD CONSTRAINT booking_changed_booking_fk FOREIGN KEY (event_id, changed_booking_id)
        REFERENCES booking (event_id, id),
    ADD CONSTRAINT booking_change_ck CHECK (changed_booking_id IS NULL OR (changed_booking_id <> id AND bundle_product_id IS NULL));

CREATE INDEX booking_changed_booking_ix ON booking (changed_booking_id)
    WHERE changed_booking_id IS NOT NULL;

-- new_ticket_id: 그 자리에 새로 발급한 티켓. 결제가 끝나야 생긴다. 새 티켓의 돈은 이 booking의 결제에 있으므로 나중에 환불할 때 이 줄로 찾는다.
CREATE TABLE booking_replaced_ticket (
    booking_id    BIGINT  NOT NULL,
    position      INTEGER NOT NULL,
    event_id      BIGINT  NOT NULL,
    ticket_id     BIGINT  NOT NULL,
    new_ticket_id BIGINT,
    CONSTRAINT booking_replaced_ticket_pk PRIMARY KEY (booking_id, position),
    CONSTRAINT booking_replaced_ticket_ticket_uk UNIQUE (booking_id, ticket_id),
    CONSTRAINT booking_replaced_ticket_new_ticket_uk UNIQUE (new_ticket_id),
    CONSTRAINT booking_replaced_ticket_booking_fk FOREIGN KEY (event_id, booking_id)
        REFERENCES booking (event_id, id),
    CONSTRAINT booking_replaced_ticket_ticket_fk FOREIGN KEY (event_id, ticket_id)
        REFERENCES ticket (event_id, id),
    CONSTRAINT booking_replaced_ticket_new_ticket_fk FOREIGN KEY (event_id, new_ticket_id)
        REFERENCES ticket (event_id, id),
    CONSTRAINT booking_replaced_ticket_position_ck CHECK (position >= 1)
);

-- 쿠폰을 쓴 때의 할인 — 주최자가 그 뒤 쿠폰 할인을 바꿔도 이미 쓴 쿠폰은 그대로다. 변경할 때 새 티켓에 같은 비율을 적용한다.
ALTER TABLE coupon_use
    ADD COLUMN discount_kind VARCHAR(20),
    ADD COLUMN discount_value BIGINT;

UPDATE coupon_use SET discount_kind = coupon.discount_kind, discount_value = coupon.discount_value
FROM coupon WHERE coupon.id = coupon_use.coupon_id;

ALTER TABLE coupon_use ALTER COLUMN discount_kind SET NOT NULL;
ALTER TABLE coupon_use ALTER COLUMN discount_value SET NOT NULL;
ALTER TABLE coupon_use
    ADD CONSTRAINT coupon_use_discount_kind_ck CHECK (discount_kind IN ('FIXED_AMOUNT', 'RATE')),
    ADD CONSTRAINT coupon_use_discount_value_ck CHECK (discount_value >= 1);
