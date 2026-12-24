# 한 바퀴 테스트

주최자 신청부터 관객이 QR을 받고, 입구에서 그 QR을 읽고, 표를 바꾸고 취소하기까지를 실제 브라우저로 돈다. API 서버, 화면, 가짜 결제 서버(`tools/fake-toss`)는 테스트가 띄우고 끝나면 내린다. 토스 키는 필요 없다.

저장소 루트에서:

```bash
docker compose up -d
./gradlew :app-api:bootJar
cd web
npx playwright install chromium   # 처음 한 번
npm run build
npm run e2e
```

- 코드를 고쳤으면 `bootJar`와 `npm run build`를 다시 한다. 테스트는 빌드된 것을 띄운다.
- 8080, 3000, 4100 포트가 비어 있어야 한다.
- 데이터는 로컬 DB에 남는다. 이름과 이메일이 돌릴 때마다 달라 여러 번 돌려도 된다.
- 첫 관리자는 관리자가 한 명도 없을 때만 만들어진다. 로컬 DB에 이미 관리자가 있으면 `FIRST_SUPER_ADMIN_EMAIL`과 `FIRST_SUPER_ADMIN_PASSWORD`에 그 계정을 준다.
- 실패하면 `test-results/`에 화면 기록(trace)과 서버 로그(`servers/api.log`)가 남는다. 기록은 `npx playwright show-trace <trace.zip>`으로 연다.
