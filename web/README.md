# web

ticket-on 화면 (Next.js + TypeScript). 규칙은 루트의 `docs/rules/web.md`, Next.js 버전 관련 안내는 `AGENTS.md`.

```bash
npm install
npm run dev        # http://localhost:3000
npm run build
npm test           # Vitest
npm run e2e        # 주최자 신청부터 QR까지 실제 브라우저로 도는 테스트 (e2e/README.md)
npm run api:types  # 서버(:8080) 실행 중일 때 OpenAPI → src/shared/api/schema.d.ts
```

서버까지 함께 보려면 저장소 루트에서 `docker compose up -d`로 DB를, `./gradlew :app-api:bootRun`으로 서버(:8080)를 띄운다. 화면은 `/api` 요청을 그 서버로 넘긴다. 다른 서버를 보려면 `API_SERVER_URL`을 준다. 그림이 다른 곳에 있으면 `IMAGE_BASE_URL`도 준다. 두 값은 빌드할 때 정해진다. 로컬 서버는 메일을 보내지 않고 로그에 적으므로 인증 링크와 재설정 링크는 로그에서 찾는다.

서버를 부르는 방법은 `src/shared/api/README.md`에 있다.
