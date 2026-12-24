# 17. 화면 목록과 Figma 위치

화면을 만들 때 **어느 Figma 화면을 보고, 어느 주소에 두는지**를 적은 표입니다. 무엇을 보여 주는지는 `13-ia.md`와 각 기능 문서가 기준이고, 모양은 Figma가 기준입니다.

**Figma 파일** — https://www.figma.com/design/LUBGZagmOrFkLjX892hEUT
화면 하나를 열 때는 주소 뒤에 `?node-id=번호`를 붙입니다. 표의 `32:141`은 `?node-id=32-141`입니다.

**주소** — 굵은 것은 서버가 메일·로그인에서 이미 쓰고 있어 바꿀 수 없습니다. 나머지는 이 표의 주소로 만듭니다.

---

## 관객 · 공개 (모바일 390)

### 찾기와 예매

| 화면 | 주소 | Figma |
|---|---|---|
| 홈 · 행사 목록 | **`/`** | 32:3 |
| 행사 목록 / 검색 결과 없음 | `/` | 92:2635 |
| 행사 상세 | `/events/{eventId}` | 32:141 |
| 행사 상세 / 예매 오픈 전 | 〃 | 92:1937 |
| 행사 상세 / 판매 일시 중단 | 〃 | 92:2078 |
| 행사 상세 / 종료된 행사 | 〃 | 92:2199 |
| 행사 상세 / 암호 입력 | 〃 | 92:2342 |
| 행사 상세 / 내려간 행사 · 삭제된 행사 | 〃 | 49:1231 |
| 회차 선택 | `/events/{eventId}/booking` | 34:191 |
| 좌석 선택 | `/events/{eventId}/booking/seats` | 34:308 |
| 매수 선택 | `/events/{eventId}/booking/quantity` | 50:1189 |
| 결제 | `/events/{eventId}/booking/payment` | 34:516 |
| 결제 / 쿠폰 오류 | 〃 | 77:1662 |
| 결제 / 시간이 지남 | 〃 | 92:2399 |
| 결제 / 결제 실패 | 〃 | 92:2513 |
| 결제 / 결제 확인 중 | 〃 | 92:2592 |
| 예매 완료 | `/bookings/{bookingId}/complete` | 36:393 |
| 신고하기 | `/events/{eventId}/report` | 52:1663 |

### 예매한 뒤

| 화면 | 주소 | Figma |
|---|---|---|
| 내 티켓 · 예매 내역 | `/tickets` | 36:470 |
| 내 티켓 / 예매 없음 | 〃 | 92:2676 |
| 티켓 (QR) — 라이트 · 다크 | `/tickets/{ticketId}` | 36:636 · 36:692 |
| 예매 취소 | `/tickets/events/{eventId}/cancel` | 36:709 |
| 좌석 변경 · 계산 확인 | `/bookings/{bookingId}/change` | 50:1289 |
| 결제·환불 내역 | `/bookings/{bookingId}/payments` | 50:1376 |
| QR 재발행 신청 | `/bookings/{bookingId}/reissue` | 51:1310 |
| 묶음권 · 그날 포기 | `/tickets/{ticketId}/forfeit` | 51:1396 |

**취소만 행사 주소에 둡니다.** 여러 예매 건의 표를 한 화면에서 함께 고를 수 있어야 합니다 (`13` 참조).

### 마이

| 화면 | 주소 | Figma |
|---|---|---|
| 마이 | `/my` | 51:1470 |
| 알림함 | `/my/notifications` | 51:1580 |
| 알림 설정 | `/my/notification-settings` | 52:1524 |
| 오픈 알림 신청한 행사 | `/my/open-alerts` | 94:2415 |
| 계정 정보 | `/my/account` | 94:2293 |
| 회원 탈퇴 / 막힘 | `/my/withdrawal` | 52:1610 |

### 로그인과 가입

| 화면 | 주소 | Figma |
|---|---|---|
| 로그인 | `/login` | 46:644 |
| 회원가입 / 번호 중복 | `/signup` | 46:771 |
| 카카오·구글 로그인 뒤 돌아오는 곳 | **`/oauth/result`** | 화면 없음 — 바로 다음 화면으로 넘김 |
| 추가 정보 입력 (카카오·구글 가입) | `/signup/additional` | 46:908 |
| 회원가입 / 이메일 인증 완료 | **`/verify-email`** | 92:2717 |
| 비밀번호 찾기 | `/forgot-password` | 46:1002 |
| 비밀번호 재설정 / 새 비밀번호 | **`/reset-password`** | 92:2758 |

### 공개 페이지와 링크

| 화면 | 주소 | Figma |
|---|---|---|
| 주최자 페이지 | `/organizers/{organizerId}` | 48:882 |
| 운영진 프로필 | `/staff/{staffAccountId}` | 48:1021 |
| 공유받은 티켓 | `/t/{QR 열쇠}` | 48:1091 |
| 공유받은 티켓 / 무효 | 〃 | 48:1127 |
| 초대권 / 단체 링크 | `/i/{링크 열쇠}` | 49:1027 |
| 초대권 / 넘기기 모드 | 〃 | 49:1133 |
| 초대권 / 한 장 링크 | 〃 | 94:2486 |
| 초대권 / 회수됨 | 〃 | 49:1190 |
| 마케팅 수신 거부 완료 | `/unsubscribe/{열쇠}` | 49:1280 |
| 이용약관 | `/terms` | 103:2395 |
| 개인정보처리방침 | `/privacy` | 103:2486 |

---

## 검표 (모바일 390 · 태블릿 820)

기본이 **다크**입니다. 감싸는 요소에 `data-theme="dark"`를 둡니다.

| 화면 | 주소 | Figma |
|---|---|---|
| 검표 로그인 | `/checkin/login` | 53:335 |
| 입구 선택 | `/checkin/entrance` | 53:394 |
| 스캔 | `/checkin` | 37:18 |
| 결과 / 유효 · 이미 입장 · 다른 날짜 | 〃 | 37:70 · 37:121 · 37:178 |
| 수동 검색 / 여러 명 · 찾음 · 못 찾음 | 〃 | 38:138 · 38:239 · 38:309 |
| 태블릿 · 스캔과 결과 (운영진) | 〃 | 39:250 |
| 태블릿 · 티켓 없이 입장 처리 (운영진) | 〃 | 39:300 |

결과의 나머지 종류(취소됨, 재발행됨, 아직 검표 전 …)는 `10`의 "결과 화면" 표대로 같은 틀에 문구만 바꿉니다.

---

## 주최 관리 (데스크톱 1440)

주소의 `{o}`는 주최자, `{e}`는 행사입니다.

### 시작

| 화면 | 주소 | Figma |
|---|---|---|
| 주최자 로그인 · 가입 | `/organizer/login` · `/organizer/signup` | 관객 로그인·가입과 같은 틀 (46:644, 46:771) |
| 이메일 인증 · 비밀번호 재설정 | **`/organizer/verify-email`** · **`/organizer/reset-password`** | 관객과 같은 틀 (92:2717, 92:2758) |
| 소속 없음 | **`/organizer`** | 54:804 |
| 소속 없음 / 닫은 주최자가 있을 때 | 〃 | 104:10681 |
| 주최자 신청서 | `/organizer/applications/new` | 54:865 |
| 심사 중 | `/organizer` | 54:1009 |
| 내 행사 | `/organizer/{o}/events` | 40:74 |

### 행사 만들기

| 화면 | 주소 | Figma |
|---|---|---|
| 1 기본 정보 | `/organizer/{o}/events/{e}/setup/basic` | 41:329 |
| 2 회차 | `…/setup/schedule` | 55:913 |
| 3 좌석 배치도 에디터 | `…/setup/seat-map` | 41:520 |
| 4 가격·할인 | `…/setup/pricing` | 55:1141 |
| 5 판매 설정 | `…/setup/sales` | 56:1162 |
| 6 입구·검표 계정 | `…/setup/checkin` | 56:1407 |
| 7 검토 → 판매 시작 | `…/setup/review` | 56:1589 |

### 행사 운영

| 화면 | 주소 | Figma |
|---|---|---|
| 예매 현황 — 데스크톱 · 모바일 | `/organizer/{o}/events/{e}` | 40:320 · 59:2510 |
| 예매 현황 / 판매 중단 확인 · 중단됨 · 관리자 조치 | 〃 | 95:3569 · 95:3787 · 95:3972 |
| 예매 현황 / 연기 승인 대기 | 〃 | 95:4337 |
| 예매 현황 / 수정 요청 받음 | 〃 | 104:7735 |
| 입장 현황 | `…/entries` | 57:1778 |
| 관계자석 · 초대권 | `…/invitations` | 42:573 |
| 초대권 발권 | `…/invitations/new` | 57:1550 |
| 관계자석 정하기 (판매를 시작한 뒤) | `…/invitations/staff-seats` | 3 좌석 배치도 에디터와 같은 배치도 (41:520) |
| 검표 · 비밀번호 재발급 확인 | `…/checkin` | 95:2989 · 95:3254 |
| 정산 | `…/settlement` | 42:804 |
| 설정 (판매 중 수정 범위) | `…/settings` | 74:2795 |
| 연기 신청 | `…/sessions/{회차}/postpone` | 95:4157 |
| 장소 변경 신청 | `…/venue-change` | 95:4518 |
| 장소 변경 신청 / 새 배치도 그리기 | `…/venue-change/seat-map/{초안}` | 3 좌석 배치도 에디터와 같은 배치도 (41:520) |
| 회차 취소 | `…/sessions/{회차}/cancel` | 58:1767 |
| 행사 취소 | `…/cancel` | 95:4979 |
| 출연자 변경 알림 | `…/sessions/{회차}/performer-change` | 58:1937 |
| 공연 지연 처리 | `…/sessions/{회차}/delay` | 58:2111 |
| 공연 중단 처리 | `…/sessions/{회차}/interruption` | 95:4781 |

### 주최자와 나

| 화면 | 주소 | Figma |
|---|---|---|
| 운영진 | `/organizer/{o}/staff` | 59:2211 |
| 소유자 이전 신청 (운영자) | `/organizer/{o}/staff/ownership-claim` | 95:5153 |
| 주최자 공개 정보 | `/organizer/{o}/public-profile` | 66:2485 |
| 주최자 정보 · 정산 계좌 (소유자) | `/organizer/{o}/settings` | 59:2360 |
| 내 프로필 | `/organizer/me` | 95:2740 |

---

## 관리자 (데스크톱 1440)

| 화면 | 주소 | Figma |
|---|---|---|
| 처리 목록 | **`/admin`** | 43:96 |
| 처리 / 주최자 신청 심사 | `/admin/tasks/{종류}/{번호}` | 60:243 |
| 처리 / 신고 | 〃 | 60:437 |
| 처리 / 취소 문의 | 〃 | 61:1424 (대신 취소) |
| 처리 / 연기 승인 | 〃 | 96:707 |
| 처리 / 장소 변경 승인 | 〃 | 96:921 |
| 처리 / 불가항력 확인 | 〃 | 96:1214 |
| 처리 / QR 재발행 | 〃 | 96:1416 |
| 처리 / 정산 계좌 · 사업자 정보 변경 확인 | 〃 | 96:1614 |
| 처리 / 소유자 이전 | 〃 | 96:1823 |
| 처리 / 닫힌 주최자 다시 열기 | 〃 | 104:2729 |
| 처리 / 미수금 납부 확인 | 〃 | 104:2920 |
| 처리 / 비사업자 주최자 정보 제공 | 〃 | 104:3067 |
| 처리 / 수정 완료 확인 | 〃 | 104:3258 |
| 처리 / 주최자명 변경 확인 | 〃 | 104:3443 |
| 주최자 | `/admin/organizers` | 96:2032 |
| 주최자 상세 · 정지 | `/admin/organizers/{organizerId}` | 61:1593 |
| 행사 | `/admin/events` | 96:2413 |
| 행사 / 관리자 미리보기 | `/admin/event-pages/{공개 주소}` | (관객 행사 상세와 같음) |
| 행사 / 기타 카테고리 | `/admin/events/categories` | 96:2763 |
| 예매 찾기 · 대신 취소 | `/admin/bookings` | 61:1424 |
| 사용자 찾기 / 결과 · 이용 정지 | `/admin/users` | 96:3033 · 96:3269 |
| 운영진 찾기 | `/admin/staff` | 96:3561 |
| 정산 완료 처리 | `/admin/settlements` | 96:3863 |
| 정산 완료 처리 / 확인 | `/admin/settlements/{eventId}` | 96:4124 |
| 마케팅 발송 | `/admin/marketing` | 96:4361 |
| 차단 목록 | `/admin/blocks` | 96:4556 |
| 관리자 계정 · 만들기 | `/admin/admins` | 96:4879 · 96:5137 |

관리자 로그인은 `/admin/login`이고, 관객 로그인 틀에서 가입·카카오·구글을 뺍니다.

---

## 컴포넌트

Figma 컴포넌트 하나가 `web/src/shared/ui`의 컴포넌트 하나입니다. 이름과 상태(Variant, Size, State)를 그대로 씁니다.

| 묶음 | 컴포넌트 (Figma) |
|---|---|
| 버튼 | Button 13:180 · Button Danger 13:303 · Icon Button 13:408 |
| 입력 | Text Field 14:178 · Select 14:355 · Text Area 14:390 |
| 선택 | Checkbox 15:44 · Radio 15:67 · Switch 15:86 · Quantity Stepper 15:124 · Checkbox Field 15:129 · Radio Field 15:135 |
| 칩·배지 | Chip 16:36 · Date Chip 16:59 · Badge 16:89 |
| 이동 | Top App Bar 17:47 · Tab Bar 17:143 · Tab 17:158 · Sidebar Item 17:181 · Sidebar 17:345 · Wizard Steps 17:628 |
| 안내 | Toast 18:28 · Banner 18:76 · Dialog 18:157 · Bottom Sheet 18:162 · Timer 18:200 · Empty State 18:202 |
| 목록·카드 | List Item 19:42 · Event Card 19:67 · Session Option 19:92 · Ticket Row 19:134 · Summary Row 19:146 · Avatar 64:81 · Notification Item 64:94 |
| 좌석 | Seat 20:33 · Editor Seat 20:43 · Zone Legend Item 20:48 · Stage 20:52 · Selection Bar 20:117 |
| 티켓·검표 | Ticket Card 22:409 · Check-in Result 23:99 · ID Check Bar 23:110 · Check-in Header 37:2 |
| 표·현황 | Stat Card 24:11 · Table Header Cell 24:34 · Table Cell 24:52 · Page Header 24:54 · Progress Bar 95:5921 |

**화면 옆 "설계 메모"는 만들지 않습니다.** Figma에서 화면 오른쪽에 붙은 글은 왜 그렇게 그렸는지 적은 메모이고, 화면에 나오는 글이 아닙니다.
