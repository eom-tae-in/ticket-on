# 가짜 결제 서버

토스페이먼츠 테스트 키 없이 결제 흐름을 로컬에서 끝까지 볼 때 쓴다. 토스 API(승인·취소·주문 조회)와 결제창을 같은 모양으로 흉내 내므로, 서버와 화면은 주소만 바꿔 끼우고 코드는 그대로 쓴다. 실제 결제창 모양과 카드사 동작은 확인할 수 없다. 테스트 키를 받으면 이 서버 없이 다시 확인한다.

```bash
node tools/fake-toss/server.mjs            # http://localhost:4100
```

API 서버와 배치에 `TOSS_API_BASE_URL=http://localhost:4100`을 넣고 띄운다. 화면 서버에는 `TOSS_CLIENT_KEY=test_ck_local`(아무 값이나)과 `TOSS_SDK_URL=http://localhost:4100/v2/standard`를 넣는다. 운영 프로필(`prod`)은 이 값을 읽지 않는다.

| 환경 변수 | 뜻 |
|---|---|
| `FAKE_TOSS_PORT` | 포트. 기본 4100 |
| `FAKE_TOSS_WEBHOOK_URL` | 넣으면 결제 상태가 바뀔 때 이 주소로 웹훅을 보낸다. API 서버의 주소는 `http://localhost:8080/api/webhooks/toss` |

결제창에서 결과를 고른다: 승인, 카드 한도 초과로 거절, 승인되지만 응답이 없음, 승인되지 않고 응답도 없음, 카드 인증 실패, 창 닫기. 결제 기록은 메모리에만 있어 서버를 끄면 사라진다.
