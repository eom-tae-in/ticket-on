-- 재고 — 회차 × 좌석, 회차 × 수량형 구역 (#54)
-- 근거: docs/14 "재고는 회차에만 붙습니다"(지정형은 좌석마다 팔렸나 · 선점 중인가 · 판매 제외인가, 수량형은 정원과 잔여 숫자 · 관계자 확보 수),
--       "무엇이 무엇을 가리키나"(좌석 판매 상태 → 회차 + 좌석), docs/02 "판매 제외는 회차 단위입니다", docs/06 "두 사람이 동시에 같은 자리를
--       눌렀다면", docs/09 "관계자석 확보", docs/99 E "재고 · 초대권"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.
--
-- 줄이 생기고 없어지는 때: 회차 · 좌석 · 수량형 구역이 생기면 그만큼 줄을 만들고, 지워지면 줄을 지운다(행사의 알림을 재고가 듣는다). 도면과 달리
--   지운 줄을 남기지 않는다 — 취소 · 회수된 티켓은 재고가 아니라 회차 · 좌석 · 구역을 가리킨다. 선점 · 티켓이 걸린 줄은 지우지 않는다(도메인
--   EventInventory).
-- 동시성: 관객의 선점은 조건부 갱신 한 문장이다 — 좌석은 "WHERE status = 'AVAILABLE'", 수량형은 "WHERE 잔여 >= n". 바뀐 줄 수가 기대보다 적으면
--   진 것이다(docs/rules/persistence.md "동시성"). 여러 줄을 잡을 때는 회차 → 좌석(구역) id 순서로 잠근다.
--   회차 · 도면을 고치는 흐름은 행사 줄을 FOR UPDATE로 쥔 채 지울 · 바꿀 재고 줄을 FOR UPDATE로 잠그고 읽는다.
-- 매진은 저장하지 않는다 — 잔여가 0인 순간의 표시다(docs/04).

-- 재고가 가리키는 회차가 같은 행사의 것인지 표가 볼 수 있게 (행사, 회차) · (행사, 좌석) 짝을 유일 키로 둔다. id가 이미 유일하므로 줄을 더 막지는
-- 않는다. 구역은 V23이 두었다(event_zone_event_id_uk).
ALTER TABLE event_session ADD CONSTRAINT event_session_event_id_uk UNIQUE (event_id, id);
ALTER TABLE event_seat ADD CONSTRAINT event_seat_event_id_uk UNIQUE (event_id, id);

-- 좌석 재고 한 줄 = 한 회차에서 좌석 하나의 판매 상태(도메인 SeatStock). 도면의 모든 좌석에 있다 — 비활성 좌석 · 구역에 배정하지 않은 좌석도.
-- 상태(status): 빈자리(AVAILABLE) · 선점 중(HELD) · 팔림(SOLD) · 판매 제외(EXCLUDED) · 초대 발권(INVITED). 값은 도메인 enum 이름 그대로다.
-- hold_id: 선점 중일 때 그 선점. ticket_id: 팔렸거나 초대 발권일 때 그 티켓. 선점 표(#71) · 티켓 표(#57)를 만드는 마이그레이션이 외래 키를 더한다.
-- invited_on_excluded_seat: 초대 발권일 때 판매 제외 좌석에 걸린 초대권인지 — 회수하면 판매 제외로 돌아간다(docs/99 E).
CREATE TABLE seat_stock (
    session_id               BIGINT      NOT NULL,
    seat_id                  BIGINT      NOT NULL,
    event_id                 BIGINT      NOT NULL,
    status                   VARCHAR(20) NOT NULL,
    hold_id                  BIGINT,
    ticket_id                BIGINT,
    invited_on_excluded_seat BOOLEAN     NOT NULL,
    CONSTRAINT seat_stock_pk PRIMARY KEY (session_id, seat_id),
    CONSTRAINT seat_stock_session_fk FOREIGN KEY (event_id, session_id)
        REFERENCES event_session (event_id, id),
    CONSTRAINT seat_stock_seat_fk FOREIGN KEY (event_id, seat_id)
        REFERENCES event_seat (event_id, id),
    CONSTRAINT seat_stock_status_ck CHECK (status IN ('AVAILABLE', 'HELD', 'SOLD', 'EXCLUDED', 'INVITED')),
    -- 선점 중인 좌석만 선점을 갖는다. 양쪽 다 NULL이 되지 않는 식이다
    CONSTRAINT seat_stock_hold_ck CHECK ((status = 'HELD') = (hold_id IS NOT NULL)),
    -- 팔렸거나 초대 발권인 좌석만 티켓을 갖는다
    CONSTRAINT seat_stock_ticket_ck CHECK ((status IN ('SOLD', 'INVITED')) = (ticket_id IS NOT NULL)),
    CONSTRAINT seat_stock_invited_on_excluded_ck CHECK (NOT invited_on_excluded_seat OR status = 'INVITED')
);

-- 한 선점이 잡은 좌석을 찾는다 — 선점 해제 · 만료 정리 · 판매 확정.
CREATE INDEX seat_stock_hold_ix ON seat_stock (hold_id)
    WHERE hold_id IS NOT NULL;

-- 좌석이 지워질 때 그 좌석의 회차마다의 재고를 찾는다(기본 키는 회차가 앞이다).
CREATE INDEX seat_stock_seat_ix ON seat_stock (seat_id);

-- 수량형 재고 한 줄 = 한 회차에서 수량형 구역 하나의 수량(도메인 QuantityZoneStock).
-- 잔여 = 정원 − 판매 − 선점 − (관계자 확보 수와 초대 발권 수 중 큰 쪽) — 저장하지 않고 계산한다(docs/99 E "재고 · 초대권").
CREATE TABLE quantity_zone_stock (
    session_id           BIGINT  NOT NULL,
    zone_id              BIGINT  NOT NULL,
    event_id             BIGINT  NOT NULL,
    capacity             INTEGER NOT NULL,
    sold_count           INTEGER NOT NULL,
    held_count           INTEGER NOT NULL,
    staff_reserved_count INTEGER NOT NULL,
    invited_count        INTEGER NOT NULL,
    CONSTRAINT quantity_zone_stock_pk PRIMARY KEY (session_id, zone_id),
    CONSTRAINT quantity_zone_stock_session_fk FOREIGN KEY (event_id, session_id)
        REFERENCES event_session (event_id, id),
    CONSTRAINT quantity_zone_stock_zone_fk FOREIGN KEY (event_id, zone_id)
        REFERENCES event_zone (event_id, id),
    CONSTRAINT quantity_zone_stock_capacity_ck CHECK (capacity >= 1),
    CONSTRAINT quantity_zone_stock_counts_ck CHECK (
        sold_count >= 0 AND held_count >= 0 AND staff_reserved_count >= 0 AND invited_count >= 0),
    -- 잔여가 음수가 되지 않는다
    CONSTRAINT quantity_zone_stock_within_capacity_ck CHECK (
        sold_count + held_count + staff_reserved_count <= capacity AND sold_count + held_count + invited_count <= capacity)
);

-- 구역이 지워지거나 정원이 바뀔 때 그 구역의 회차마다의 재고를 찾는다.
CREATE INDEX quantity_zone_stock_zone_ix ON quantity_zone_stock (zone_id);

-- 이미 있는 회차 · 좌석 · 수량형 구역의 처음 재고 — 지우지 않은 것끼리. 아직 팔린 것이 없어 모두 빈자리다.
INSERT INTO seat_stock (session_id, seat_id, event_id, status, invited_on_excluded_seat)
SELECT event_session.id, event_seat.id, event_session.event_id, 'AVAILABLE', FALSE
FROM event_session
JOIN event_seat ON event_seat.event_id = event_session.event_id
WHERE event_session.deleted_at IS NULL AND event_seat.deleted_at IS NULL;

INSERT INTO quantity_zone_stock (session_id, zone_id, event_id, capacity, sold_count, held_count, staff_reserved_count, invited_count)
SELECT event_session.id, event_zone.id, event_session.event_id, event_zone.capacity, 0, 0, 0, 0
FROM event_session
JOIN event_zone ON event_zone.event_id = event_session.event_id
WHERE event_session.deleted_at IS NULL AND event_zone.deleted_at IS NULL AND event_zone.kind = 'QUANTITY';
