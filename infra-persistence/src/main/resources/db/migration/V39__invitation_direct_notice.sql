-- V39 직접 알려야 할 초대권 (#88) — 도메인 DirectInvitationNotice. 링크만 복사해 보낸 초대권에 알릴 일(회차 취소 · 연기 등)이 생기면 한 줄을 남겨
-- 주최자 화면에 띄운다(docs/09 "회차가 취소되거나 바뀌면"). 주최자가 알렸다고 하면 confirmed_at이 생긴다. 지우지 않는다.
CREATE TABLE invitation_direct_notice (
    id            BIGINT       GENERATED ALWAYS AS IDENTITY,
    invitation_id BIGINT       NOT NULL,
    -- 알릴 일 한 줄 — "3월 14일(일) 19:00 회차 취소"
    summary       VARCHAR(200) NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL,
    confirmed_at  TIMESTAMPTZ,
    CONSTRAINT invitation_direct_notice_pk PRIMARY KEY (id),
    CONSTRAINT invitation_direct_notice_invitation_fk FOREIGN KEY (invitation_id)
        REFERENCES invitation (id),
    CONSTRAINT invitation_direct_notice_confirmed_ck CHECK (confirmed_at >= created_at)
);

CREATE INDEX invitation_direct_notice_invitation_ix ON invitation_direct_notice (invitation_id);
