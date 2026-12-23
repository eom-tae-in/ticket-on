-- 로그인 시도 제한 (#258)
-- 근거: docs/01 "로그인 시도 제한" — 같은 계정에 같은 접속 주소로 10번 연속 틀리면 15분 막는다. docs/99 C
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 한 줄 = 한 계정에 한 접속 주소로 이어서 실패한 로그인. 성공하면 줄을 지운다.
-- 계정은 id가 아니라 적은 이메일로 가른다. 가입한 적 없는 이메일도 똑같이 세야 막히는지를 보고 가입 여부를 알아낼 수 없다.
-- 가입하지 않은 사람의 이메일일 수도 있어 원문을 두지 않고, 소문자로 바꾼 이메일의 SHA-256(16진수)만 둔다.
-- 보관: 마지막 시도에서 24시간. 매일 지운다.
CREATE TABLE login_attempt (
    account_kind      VARCHAR(20) NOT NULL,
    email_hash        CHAR(64)    NOT NULL,
    client_address    VARCHAR(50) NOT NULL,
    failure_count     INTEGER     NOT NULL,
    last_attempted_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT login_attempt_pk PRIMARY KEY (account_kind, email_hash, client_address),
    CONSTRAINT login_attempt_account_kind_ck CHECK (account_kind IN ('AUDIENCE', 'STAFF', 'ADMIN', 'CHECKIN')),
    CONSTRAINT login_attempt_failure_count_ck CHECK (failure_count >= 0)
);

CREATE INDEX login_attempt_last_attempted_at_ix ON login_attempt (last_attempted_at);
