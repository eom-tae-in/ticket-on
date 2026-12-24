-- V39 초대권 (#85, #86) — 도메인 Invitation. 받는 사람 하나에 한 줄이고, 티켓은 ticket 표에 있다(parent_kind = 'INVITATION').
-- 회차 · 구역 · 좌석은 티켓이 갖고, 회수됐는지도 티켓의 취소로 안다(docs/09, docs/14 "티켓의 부모").
CREATE TABLE invitation (
    id                BIGINT       GENERATED ALWAYS AS IDENTITY,
    event_id          BIGINT       NOT NULL,
    invitation_number VARCHAR(12)  NOT NULL,
    kind              VARCHAR(20)  NOT NULL,
    recipient         VARCHAR(50)  NOT NULL,
    delivery          VARCHAR(20)  NOT NULL,
    email             VARCHAR(254),
    phone_number      VARCHAR(20),
    -- 링크 페이지 주소의 열쇠. 추측할 수 없다
    link_key          VARCHAR(32)  NOT NULL,
    issued_at         TIMESTAMPTZ  NOT NULL,
    CONSTRAINT invitation_pk PRIMARY KEY (id),
    CONSTRAINT invitation_event_fk FOREIGN KEY (event_id)
        REFERENCES event (id),
    CONSTRAINT invitation_number_uk UNIQUE (invitation_number),
    CONSTRAINT invitation_link_key_uk UNIQUE (link_key),
    CONSTRAINT invitation_kind_ck CHECK (kind IN ('INDIVIDUAL', 'GROUP')),
    CONSTRAINT invitation_recipient_ck CHECK (char_length(recipient) > 0),
    -- 문자 · 이메일로 보내는 초대권은 그 연락처가 있다
    CONSTRAINT invitation_delivery_ck CHECK (
        delivery IN ('COPY_LINK', 'SMS', 'EMAIL')
        AND (delivery <> 'SMS' OR phone_number IS NOT NULL)
        AND (delivery <> 'EMAIL' OR email IS NOT NULL))
);

-- 한 행사의 초대권 목록 — 최근에 발권한 것부터.
CREATE INDEX invitation_event_ix ON invitation (event_id, id);
