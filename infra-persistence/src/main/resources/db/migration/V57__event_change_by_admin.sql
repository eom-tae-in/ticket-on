-- 관리자가 주최자 대신 출연자 변경을 알리면(docs/01 "신고") 이력의 "누가 바꿨는지"는 운영진이 아니다. 계정은 비우고 닉네임 칸에 "관리자"를 남긴다.
ALTER TABLE event_change_history ALTER COLUMN changed_by_staff_account_id DROP NOT NULL;
