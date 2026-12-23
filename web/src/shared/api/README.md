# 서버 호출

## 타입

`schema.d.ts`는 서버의 OpenAPI 명세에서 **자동 생성**됩니다. 손으로 고치지 않습니다.

```bash
# 서버(app-api)를 띄운 상태에서
npm run api:types
```

서버 Request/Response가 바뀌면 다시 생성하고, 화면 빌드에서 어긋난 곳을 고칩니다. 머지할 때 이 파일이 충돌하면 합치지 말고 다시 생성합니다.

## 부르는 법

```ts
const { returnPath } = await call(api.POST("/api/auth/audience/login", { body: { email, password } }));
```

- **성공하면 값**, 실패하면 `ApiError`를 던집니다. `error.message`는 화면에 그대로 보이고, `error.code`로 갈래를 나누고, `error.fieldErrors`를 칸 아래에 보입니다.
- **CSRF 토큰**은 `api`가 알아서 싣습니다. 영역마다 따로 받고, 로그인하거나 로그아웃하면 새로 받습니다.
- **로그인이 필요하다는 답(401)** 이면 그 영역의 로그인 화면으로 가고, 로그인하면 보던 화면으로 돌아옵니다. 로그인하지 않아도 되는 화면이면 `call(…, { loginOptional: true })`로 부릅니다.
- 입력 칸이 있는 화면은 `shared/lib/useSubmit`을 씁니다. 처리 중, 오류 문구, 칸별 오류를 함께 다룹니다.

## 서버에서 그리는 화면

행사 페이지처럼 링크 미리보기가 떠야 하는 화면은 서버에서 그립니다. 그때는 `api` 대신 `serverApi()`를 씁니다.

```ts
const event = await call((await serverApi()).GET("/api/public/events/{publicAddress}", { params }), { loginOptional: true });
```

보는 사람의 쿠키를 함께 보내므로 `Suspense` 안에서만 부를 수 있습니다. 조회에만 씁니다.
