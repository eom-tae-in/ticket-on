---
paths:
  - "web/**"
---

# 화면(web) 규칙

- `web/AGENTS.md`를 먼저 읽는다. 설치된 Next.js 버전은 학습 데이터와 다를 수 있다 — `web/node_modules/next/dist/docs/`의 문서를 기준으로 쓴다.
- 영역은 **사용하는 사람별**로 나눈다 (`docs/13-ia.md`, Figma 페이지와 같음):
  - `src/app/(audience)/` 관객 — 모바일 우선, URL에 영역 이름 없음
  - `src/app/checkin/` 검표 — 모바일·태블릿
  - `src/app/organizer/` 주최 — 데스크톱 우선, 현황은 모바일도
  - `src/app/admin/` 관리자
- **화면마다 주소와 Figma 위치는 `docs/17-screens.md`에 있다.** 화면을 만들기 전에 그 줄의 Figma 화면을 먼저 본다. 표에 없는 화면이 필요하면 임의로 그리지 말고 사용자에게 묻는다.
- 화면 모양은 Figma가 기준이다. 화면 옆 "설계 메모"는 화면에 나오는 글이 아니다.
- **스타일은 Tailwind CSS 4.** 색·글자·간격·모서리·그림자는 `src/shared/styles/tokens.css`의 토큰 클래스만 쓴다(`bg-bg-surface`, `text-body-medium`, `p-md`, `rounded-md`, `h-control-md`). `bg-[#6838e8]`, `p-[13px]` 같은 임의 값과 `p-4` 같은 숫자 간격은 쓰지 않는다. 화면 너비처럼 토큰이 없는 배치 값만 예외다.
- 토큰 값은 Figma 변수가 기준이다. 값을 바꿀 일이 생기면 코드에서 먼저 바꾸지 말고 사용자에게 묻는다.
- 다크 모드는 감싸는 요소의 `data-theme="dark"`로 켠다(검표 화면). 화면 코드에 `dark:` 변형을 쓰지 않는다.
- 서버 데이터 타입은 `src/shared/api/schema.d.ts`(OpenAPI에서 자동 생성)만 쓴다. 손으로 타입을 따로 만들지 않는다.
- 행사·주최자 페이지는 카톡 링크 미리보기(제목·포스터)가 떠야 하므로 서버에서 그린다.

## 폴더 (`docs/16-architecture.md` "화면(web)")

- `src/app/` 주소와 조립만. 규칙·호출·상태를 두지 않는다.
- `src/features/<기능>/` 화면 조각과 서버 호출. **features끼리는 서로 부르지 않는다.** 둘이 같이 쓰면 `src/shared`로 내린다.
- `src/shared/ui/` Figma 컴포넌트와 1:1. 이름과 상태(Variant·Size·State)를 Figma와 같게 한다. 화면에서 버튼·입력 칸을 새로 만들지 않는다.
- `src/shared/api/` 자동 생성 타입과 호출 함수(openapi-fetch). 화면에서 `fetch`를 직접 부르지 않는다.

## 도구

- 서버 호출 openapi-fetch, 다시 불러오는 데이터 TanStack Query, QR 만들기 qrcode, QR 읽기 @zxing/browser, 결제창 토스페이먼츠 SDK
- 테스트 Vitest + Testing Library, 처음부터 끝까지 도는 흐름은 Playwright
- 여기 없는 라이브러리는 PR "리뷰 포인트"에 이유를 적는다. 컴포넌트 라이브러리(MUI, shadcn 등)는 쓰지 않는다.

## 화면을 만들 때

- 비어 있음, 오류, 처리 중, 완료, 막힘을 함께 만든다. 처리 중에는 버튼을 막고 처리 중임을 보인다.
- 지금 할 수 없는 행동의 버튼은 두지 않는다. 운영자에게 소유자 전용 메뉴를 보이지 않는다.
- 오류 문구는 서버가 준 문구를 그대로 보인다. 화면에서 따로 짓지 않는다.
- 모바일에서 누르는 것은 높이 44px 이상. 폭 320px에서도 글자가 겹치거나 잘리지 않아야 한다.
- 누르는 것은 키보드로도 되고, 그림만 있는 버튼에는 이름(`aria-label`)을 붙인다.
- 영어 이름의 코드는 화면에 나오지 않는다(오류 코드, 상태 이름 포함).
