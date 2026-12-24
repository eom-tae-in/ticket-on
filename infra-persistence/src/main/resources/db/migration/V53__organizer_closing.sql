-- 주최자 닫기와 다시 열기 (#134)
-- 근거: docs/01 "탈퇴와 주최자 닫기", "닫힌 주최자를 다시 열 때"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 닫은 때. 그때 끝난 소유자 소속(staff_membership.ended_at)과 같아서, 다시 열기를 신청할 수 있는 사람을 이것으로 찾는다. 다시 열면 비운다.
ALTER TABLE organizer
    ADD COLUMN closed_at TIMESTAMP WITH TIME ZONE,
    ADD CONSTRAINT organizer_closed_at_ck CHECK (status <> 'CLOSED' OR closed_at IS NOT NULL);

-- REOPENING: 새 주최자가 아니라 닫힌 주최자(organizer_id)를 다시 여는 신청.
ALTER TABLE organizer_application
    ADD COLUMN kind VARCHAR(20) NOT NULL DEFAULT 'NEW',
    ADD CONSTRAINT organizer_application_kind_ck CHECK (kind IN ('NEW', 'REOPENING'));
ALTER TABLE organizer_application
    ALTER COLUMN kind DROP DEFAULT;
