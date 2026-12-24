# ticket-on

소규모 주최자가 좌석 배치도를 직접 만들고, 관객이 원하는 자리를 골라 예매하는 웹 서비스.

## 무엇이 기준인가

- **정책·규칙**: `docs/` 기획 문서. 기능을 만들기 전에 해당 문서를 읽는다. 처음이면 `docs/README.md` → `docs/14-domain-model.md` → `docs/02-event-model.md` → `docs/07-ticket.md` 순서.
- **화면**: Figma https://www.figma.com/design/LUBGZagmOrFkLjX892hEUT (페이지: 관객 / 검표 / 주최 / 관리자, 컴포넌트·토큰 페이지 따로)
- **화면별 주소와 Figma 위치**: `docs/17-screens.md`
- **기술 스택·구조**: `docs/16-architecture.md`
- 문서와 Figma가 다르거나, 어디에도 없는 판단이 필요하면 **임의로 정하지 말고 사용자에게 묻는다.**

## 레포 지도

```
web/                  화면 (Next.js) — 관객 (audience) / checkin / organizer / admin
app-api/              들어오는 어댑터 · API 서버 (실행 모듈)
app-batch/            들어오는 어댑터 · 정해진 시각 작업 (실행 모듈)
application/          안쪽 · 유스케이스 — <도메인>/port/in · port/out · service
domain/               안쪽 · 엔티티 — 순수 자바
infra-persistence/    나가는 어댑터 · DB (jOOQ, Flyway)
infra-payment/        나가는 어댑터 · 토스페이먼츠
infra-message/        나가는 어댑터 · 문자·이메일
infra-storage/        나가는 어댑터 · 파일
common/               순수 유틸만
build-logic/          공통 빌드 설정 (convention 플러그인)
tools/fake-toss/      가짜 결제 서버 — 토스 키 없이 로컬에서 결제 흐름을 볼 때만
docs/                 기획 문서
```

## 명령

```bash
docker compose up -d                 # 로컬 PostgreSQL 18
./gradlew build                      # 서버 전체 빌드 + 테스트 (구조 규칙 테스트 포함)
./gradlew :infra-persistence:jooqCodegen   # 마이그레이션 SQL → jOOQ 코드 생성
./gradlew :app-api:bootRun           # API 서버 (http://localhost:8080, 명세 /v3/api-docs)
cd web && npm run dev                # 화면 (http://localhost:3000)
cd web && npm run api:types          # 서버 명세 → 화면 타입 (서버 실행 중일 때)
cd web && npm run e2e                # 주최자 신청부터 QR까지 실제 브라우저로 도는 테스트 (web/e2e/README.md)
```

## 일하는 방식

- 문서에 적힌 기능은 전부 만든다. "MVP"나 "나중에"로 미루거나 임시로 대충 만들지 않는다.
- `docs/99-decisions.md`의 "만들지 않기로 한 것"은 의도적 제외다. 임의로 추가하지 않는다.
- 규칙은 `docs/rules/`에 있다. **작업하기 전에 아래 "규칙 문서"에서 해당하는 것을 모두 읽는다.** **구조 테스트(ArchitectureTest)가 실패하면 테스트가 아니라 코드를 고친다.**
- 비밀값(토스 키 등)은 레포에 넣지 않는다. `.env.example` 참고.
- 브랜치, 커밋, 이슈, PR 규칙은 `docs/rules/git-workflow.md`

## 규칙 문서

| 언제 읽나 | 문서 |
|---|---|
| 항상 | `docs/rules/architecture.md`, `docs/rules/planning-docs.md`, `docs/rules/git-workflow.md` |
| `domain/`을 고칠 때 | `docs/rules/domain.md` |
| `app-api/`, `app-batch/`를 고칠 때 | `docs/rules/inbound-adapters.md` |
| `infra-persistence/`를 고칠 때 | `docs/rules/persistence.md` |
| `web/`을 고칠 때 | `docs/rules/web.md` |

구현, 검증, CI 실패 분석을 나눠 맡을 때의 역할은 `docs/roles/`에 있다.
