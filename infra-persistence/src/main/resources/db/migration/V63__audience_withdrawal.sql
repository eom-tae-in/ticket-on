-- 관객 회원 탈퇴 (#83)와 5년 지난 예매의 관객 연결 끊기 (#84)
-- 근거: docs/01 "탈퇴와 주최자 닫기", docs/11 "데이터 보관", "법정 보존 기간이 지나면"
--
-- 탈퇴한 줄은 지우지 않고 개인정보 칸만 비운다. 예매 건 · 쿠폰 사용 · QR 재발행 신청이 이 줄을 가리키고, 예매 기록은 5년 보존 대상이다.
-- 5년이 지난 예매는 빈 줄을 새로 만들어 대신 가리키게 한다 — 이 줄도 WITHDRAWN이고 처음부터 비어 있다.
-- 비었는지는 표가 지킨다: 탈퇴한 줄에 개인정보가 남거나, 탈퇴하지 않은 줄에서 빠지면 저장되지 않는다.
ALTER TABLE audience_account ALTER COLUMN name DROP NOT NULL;
ALTER TABLE audience_account ALTER COLUMN birth_date DROP NOT NULL;
ALTER TABLE audience_account ALTER COLUMN email DROP NOT NULL;
ALTER TABLE audience_account ALTER COLUMN email_lowercase DROP NOT NULL;
ALTER TABLE audience_account ALTER COLUMN phone_number DROP NOT NULL;
ALTER TABLE audience_account ADD COLUMN withdrawn_at TIMESTAMPTZ;

ALTER TABLE audience_account
    ADD CONSTRAINT audience_account_withdrawal_ck CHECK (
        (status = 'WITHDRAWN' AND withdrawn_at IS NOT NULL
            AND name IS NULL AND birth_date IS NULL AND email IS NULL AND email_lowercase IS NULL AND phone_number IS NULL
            AND password_hash IS NULL AND email_verified_at IS NULL)
        OR (status <> 'WITHDRAWN' AND withdrawn_at IS NULL
            AND name IS NOT NULL AND birth_date IS NOT NULL AND email IS NOT NULL AND email_lowercase IS NOT NULL
            AND phone_number IS NOT NULL));
