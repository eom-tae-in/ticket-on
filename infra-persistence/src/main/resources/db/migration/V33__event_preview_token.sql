-- 미리보기 링크의 열쇠 (#58)
-- 근거: docs/03 "행사 만들기 위저드"(미리보기 링크로 관객 화면을 확인할 수 있습니다. 그 링크로는 예매가 되지 않습니다)
-- 규칙: 이미 적용된 마이그레이션 파일은 고치지 않는다. 바꿀 땐 새 버전을 추가한다.

-- 행사마다 하나. 처음 발급할 때 줄이 생기고 바뀌지 않는다. 열쇠로 행사를 찾는다 — 작성 중 행사의 상세 조회(#62).
CREATE TABLE event_preview_token (
    event_id  BIGINT                   NOT NULL PRIMARY KEY,
    token     VARCHAR(32)              NOT NULL,
    issued_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT event_preview_token_token_uk UNIQUE (token),
    CONSTRAINT event_preview_token_event_fk FOREIGN KEY (event_id)
        REFERENCES event (id)
);
