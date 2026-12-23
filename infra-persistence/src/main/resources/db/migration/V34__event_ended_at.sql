-- 행사가 끝난 시각 (#59)
-- 근거: docs/04 "전환 트리거"(판매 종료 → 행사 종료는 마지막 회차 종료 시각에 자동), docs/11 "정산 시점은 행사 종료 후 영업일 7일 이내"
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 취소되지 않은 마지막 회차의 종료 시각이다. 상태를 바꾼 작업이 돈 시각이 아니다. 정산 기한 · 보관 기간을 이 시각부터 센다.
ALTER TABLE event ADD COLUMN ended_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE event ADD CONSTRAINT event_ended_at_ck CHECK (ended_at IS NULL OR status IN ('ENDED', 'SETTLED'));
