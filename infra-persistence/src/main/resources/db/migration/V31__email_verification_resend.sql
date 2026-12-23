-- 인증 메일 다시 보내기와 제때 인증하지 않은 가입 정리 (#171)
-- 근거: docs/01 "인증 메일을 못 받았을 때"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 인증 메일을 다시 받으면 새 링크가 가고 앞의 링크는 대체된다(replaced_at). 대체된 링크도 남겨, 다시 열면 더 최근 메일이 있다고 알려 준다.
ALTER TABLE audience_email_verification_token ADD COLUMN replaced_at TIMESTAMPTZ;

ALTER TABLE staff_email_verification_token ADD COLUMN replaced_at TIMESTAMPTZ;

-- 대체되지 않은 링크는 계정마다 하나뿐이다. 저장소가 계정을 잠그고 앞의 링크를 대체하므로 보통은 걸리지 않는다. 마지막 장치다.
CREATE UNIQUE INDEX audience_email_verification_token_current_ux
    ON audience_email_verification_token (audience_account_id)
    WHERE replaced_at IS NULL;

CREATE UNIQUE INDEX staff_email_verification_token_current_ux
    ON staff_email_verification_token (staff_account_id)
    WHERE replaced_at IS NULL;

-- 인증을 기다리는 가입만 모은 색인 — 정리 작업이 전체 계정을 훑지 않게 한다.
CREATE INDEX audience_account_pending_ix ON audience_account (id) WHERE status = 'PENDING_VERIFICATION';

CREATE INDEX staff_account_pending_ix ON staff_account (id) WHERE status = 'PENDING_VERIFICATION';
