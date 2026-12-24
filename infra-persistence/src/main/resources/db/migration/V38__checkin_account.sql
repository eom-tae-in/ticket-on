-- 검표 계정 (#89)
-- 근거: docs/01 "검표 계정" — 행사마다 하나, 아이디와 비밀번호뿐이고 개인정보가 없다.
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 어느 입구인지는 여기 두지 않는다. 입구는 기기(로그인 세션)마다 고르고 입장 기록에 적힌다.
CREATE TABLE checkin_account (
    id            BIGINT       GENERATED ALWAYS AS IDENTITY,
    event_id      BIGINT       NOT NULL,
    login_id      VARCHAR(30)  NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    CONSTRAINT checkin_account_pk PRIMARY KEY (id),
    CONSTRAINT checkin_account_event_uk UNIQUE (event_id),
    CONSTRAINT checkin_account_login_id_uk UNIQUE (login_id),
    CONSTRAINT checkin_account_event_fk FOREIGN KEY (event_id)
        REFERENCES event (id)
);
