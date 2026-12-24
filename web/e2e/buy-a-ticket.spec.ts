import { expect, test, type Browser, type Page } from "@playwright/test";
import { holdUpToCamera, useFakeCamera } from "./support/camera";
import { FIRST_ADMIN } from "./support/environment";
import { linkInLastMail } from "./support/mail";
import { readQr } from "./support/qr";

const PASSWORD = "ticketon1234";
const DESKTOP = { width: 1440, height: 900 };
const PHONE = { viewport: { width: 390, height: 844 }, hasTouch: true, isMobile: true };

/** 같은 데이터베이스에서 여러 번 돌려도 이름과 이메일이 겹치지 않게 한다 */
const run = Date.now().toString(36);
const organizer = { name: "박정훈", email: `junghoon-${run}@example.com`, nickname: `정훈${run}` };
const audience = { name: "한서윤", email: `seoyun-${run}@example.com`, phoneNumber: `010${String(Date.now()).slice(-8)}` };
const organizerName = `극단 새벽 ${run}`;
const eventTitle = `열두 번째 달 ${run}`;

test("주최자가 신청해 공연을 열고, 관객이 표를 사서 친구와 나누고, 입구에서 QR을 읽고, 바꾸고, 공연이 옮겨지고, 취소한다", async ({ browser }) => {
  const organizerPage = await open(browser, { viewport: DESKTOP });

  await test.step("주최자가 가입하고 단체를 신청한다", async () => {
    await signUpStaff(organizerPage);
    await applyForOrganizer(organizerPage);
  });

  const adminPage = await open(browser, { viewport: DESKTOP });
  await test.step("관리자가 신청을 승인한다", async () => {
    await approveOrganizer(adminPage);
  });

  const checkinAccount = await test.step("주최자가 행사를 만들어 판매를 시작한다", async () => {
    await organizerPage.goto("/organizer");
    return createEvent(organizerPage);
  });

  const audiencePage = await open(browser, PHONE);
  await test.step("관객이 행사를 찾아 예매를 누르고, 가입한 뒤 그 행사로 돌아온다", async () => {
    await audiencePage.goto("/");
    await audiencePage.getByRole("link", { name: eventTitle }).click();
    await audiencePage.getByRole("link", { name: "예매하기" }).click();
    await signUpAudienceAndLogIn(audiencePage);
    await expect(audiencePage.getByRole("heading", { name: "회차 선택" })).toBeVisible();
    await expect(audiencePage.getByText(eventTitle)).toBeVisible();
  });

  await test.step("관객이 두 자리를 골라 결제한다", async () => {
    await chooseTwoSeats(audiencePage);
    await pay(audiencePage);
  });

  await test.step("관객이 티켓의 QR을 연다", async () => {
    await audiencePage.getByRole("link", { name: "티켓 보기" }).click();
    await expect(audiencePage.getByText("2장 중 1번째")).toBeVisible();
  });

  const friendPage = await open(browser, PHONE);
  const qrKey = await test.step("친구가 로그인하지 않고 공유 링크로 같은 QR을 연다", async () => {
    const qrKey = await readQr(audiencePage.getByRole("img", { name: /QR/ }).first());
    await friendPage.goto(`/t/${qrKey}`);
    await expect(friendPage.getByText(eventTitle)).toBeVisible();
    expect(await readQr(friendPage.getByRole("img", { name: /QR/ }))).toBe(qrKey);
    return qrKey;
  });

  await test.step("검표하는 사람이 로그인해 QR을 찍으면 아직 그날이 아니라고 막는다", async () => {
    const gatePage = await open(browser, PHONE);
    await useFakeCamera(gatePage);
    await gatePage.goto("/checkin/login");
    await gatePage.getByRole("textbox", { name: "검표 아이디" }).fill(checkinAccount.loginId);
    await gatePage.getByRole("textbox", { name: "비밀번호" }).fill(checkinAccount.password);
    await gatePage.getByRole("button", { name: "로그인" }).click();
    await gatePage.getByRole("button", { name: "스캔 시작" }).click();
    await holdUpToCamera(gatePage, qrKey);
    await expect(gatePage.getByText("다른 날짜 티켓")).toBeVisible();
  });

  await test.step("주최자의 내 행사에 두 장이 팔린 것으로 보인다", async () => {
    await organizerPage.goto("/organizer");
    await expect(organizerPage.getByRole("row", { name: eventTitle })).toContainText("2 / 100");
  });

  await test.step("주최자가 예매 현황을 보고 판매를 멈췄다가 다시 연다", async () => {
    await organizerPage.getByRole("link", { name: eventTitle }).click();
    await expect(organizerPage.getByRole("table", { name: "회차별 판매" })).toContainText("2 / 100");
    await pauseAndResumeSales(organizerPage);
  });

  await test.step("주최자가 제목을 고치면 예매자에게 알릴지 고른다", async () => {
    await renameEvent(organizerPage, `${eventTitle} 앙코르`);
  });

  await test.step("관객이 행사를 신고하면 관리자가 수정을 요청하고, 주최자가 고친 것을 확인해 끝낸다", async () => {
    await reportEvent(audiencePage);
    await requestCorrection(adminPage);
    await organizerPage.getByRole("link", { name: "예매 현황" }).click();
    await organizerPage.getByRole("button", { name: "수정 완료" }).click();
    await expect(organizerPage.getByText("소개 수정을 관리자가 확인하고 있습니다")).toBeVisible();
    await confirmCorrection(adminPage);
  });

  const invitationLink = await test.step("주최자가 남은 자리를 관계자석으로 빼고 초대권을 발권한다", async () => {
    await organizerPage.getByRole("link", { name: "관계자석 · 초대권" }).click();
    // 설정 탭에도 같은 이름의 링크가 있다. 화면이 바뀐 뒤에 누른다
    await expect(organizerPage.getByText("아직 발권한 초대권이 없습니다")).toBeVisible();
    await excludeLastRow(organizerPage);
    return issueGroupInvitation(organizerPage);
  });

  await test.step("담당자가 로그인하지 않고 링크를 열어 QR을 차례로 넘긴다", async () => {
    const guestPage = await open(browser, PHONE);
    await guestPage.goto(new URL(invitationLink).pathname);
    await expect(guestPage.getByRole("heading", { name: "극단 후원회 · 2석" })).toBeVisible();
    await guestPage.getByRole("button", { name: "차례로 넘기기" }).click();
    await expect(guestPage.getByText("1 / 2")).toBeVisible();
    await expect(guestPage.getByRole("img", { name: /10열 1번 입장 QR/ })).toBeVisible();
  });

  await test.step("관객이 QR 재발행을 신청하고, 관리자가 처리하면 친구의 링크가 무효가 된다", async () => {
    await requestQrReissue(audiencePage);
    await reissueQr(adminPage);
    await friendPage.reload();
    await expect(friendPage.getByText(/재발행/)).toBeVisible();
    await expect(friendPage.getByRole("img", { name: /QR/ })).toHaveCount(0);
  });

  await test.step("관객이 한 장을 다른 자리로 바꾼다", async () => {
    await changeOneSeat(audiencePage);
    await expect(audiencePage.getByText("총 2장")).toBeVisible();
    await expect(audiencePage.getByText(/^취소됨/)).toHaveCount(1);
  });

  await test.step("주최자가 연기를 신청하고 관리자가 승인하면 관객의 표가 새 날짜로 옮겨진다", async () => {
    await requestPostponement(organizerPage, daysFromToday(37));
    await approveChange(adminPage, "연기");
    await audiencePage.goto("/tickets");
    await expect(audiencePage.getByText(monthDay(daysFromToday(37))).first()).toBeVisible();
  });

  await test.step("배치가 다른 극장으로 옮기면 새 배치도로 다시 앉힌다", async () => {
    await requestVenueChange(organizerPage);
    await approveChange(adminPage, "장소 변경");
    await audiencePage.reload();
    await expect(audiencePage.getByText(/소극장 물결/).first()).toBeVisible();
  });

  await test.step("관객이 남은 표를 모두 취소하고 환불받는다", async () => {
    await cancelAll(audiencePage);
    await audiencePage.getByRole("link", { name: "지난 예매" }).click();
    await expect(audiencePage.getByRole("heading", { name: eventTitle })).toBeVisible();
    await expect(audiencePage.getByText("실 결제액 0원")).toBeVisible();

    // 새 배치도의 마흔 자리 가운데 두 자리는 초대권이다
    await organizerPage.goto("/organizer");
    await expect(organizerPage.getByRole("row", { name: eventTitle })).toContainText("0 / 38");
  });

  await test.step("주최자가 하나뿐인 회차를 취소하면 행사도 취소된다", async () => {
    await cancelLastSession(organizerPage, `${eventTitle} 앙코르`);
    await organizerPage.goto("/organizer");
    await expect(organizerPage.getByRole("table", { name: "지난 행사" }).getByRole("row", { name: eventTitle })).toContainText("취소");
  });
});

/** 사람마다 브라우저를 따로 연다 — 로그인이 섞이지 않는다 */
async function open(browser: Browser, options: Parameters<Browser["newContext"]>[0]): Promise<Page> {
  return (await browser.newContext(options)).newPage();
}

async function signUpStaff(page: Page) {
  await page.goto("/organizer/signup");
  await page.getByRole("textbox", { name: "이름", exact: true }).fill(organizer.name);
  await page.getByRole("textbox", { name: "닉네임" }).fill(organizer.nickname);
  await page.getByRole("textbox", { name: "이메일" }).fill(organizer.email);
  await page.getByRole("textbox", { name: "비밀번호" }).fill(PASSWORD);
  await page.getByRole("button", { name: "가입하기" }).click();
  await expect(page.getByText("인증 메일을 보냈습니다")).toBeVisible();

  await page.goto(await linkInLastMail(organizer.email, "/organizer/verify-email"));
  await expect(page.getByText("이메일 인증이 끝났습니다")).toBeVisible();
  await page.getByRole("link", { name: "로그인" }).click();
  await logIn(page, organizer.email, PASSWORD);
}

async function logIn(page: Page, email: string, password: string) {
  await page.getByRole("textbox", { name: "이메일" }).fill(email);
  await page.getByRole("textbox", { name: "비밀번호" }).fill(password);
  await page.getByRole("button", { name: "로그인", exact: true }).click();
}

async function applyForOrganizer(page: Page) {
  await page.getByRole("link", { name: "신청서 쓰기" }).click();
  await page.getByRole("textbox", { name: "단체명" }).fill(organizerName);
  await page.getByRole("textbox", { name: "담당자 연락처" }).fill("02-1234-5678");
  await page.getByRole("textbox", { name: "이메일" }).fill(organizer.email);
  await page.getByRole("textbox", { name: "지난 행사 또는 계획" }).fill("해마다 겨울에 정기공연을 합니다.");
  await page.getByLabel("정산 은행").selectOption({ index: 1 });
  await page.getByRole("textbox", { name: "계좌번호" }).fill("1234567890");
  await page.getByRole("textbox", { name: "예금주" }).fill(organizer.name);
  await page.getByRole("button", { name: "신청하기" }).click();
  await expect(page.getByText("심사 중입니다")).toBeVisible();
}

async function approveOrganizer(page: Page) {
  await page.goto("/admin");
  await logIn(page, FIRST_ADMIN.email, FIRST_ADMIN.password);
  await page.getByRole("link", { name: organizerName }).click();
  await expect(page.getByRole("heading", { name: organizerName })).toBeVisible();
  for (const checkbox of await page.getByRole("checkbox").all()) {
    await checkbox.check();
  }
  await page.getByRole("button", { name: "승인", exact: true }).click();
  await expect(page.getByText(`${organizerName}를 승인했습니다`)).toBeVisible();
}

/** 판매를 시작하고 검표 계정을 돌려준다 */
async function createEvent(page: Page): Promise<{ loginId: string; password: string }> {
  const next = (step: string) => page.getByRole("button", { name: `다음: ${step}` }).click();

  await page.getByRole("link", { name: "행사 만들기" }).click();
  await page.getByRole("textbox", { name: "제목" }).fill(eventTitle);
  await page.getByLabel("카테고리").selectOption("연극");
  await page.getByRole("textbox", { name: "공연장 이름" }).fill("새벽 소극장");
  await page.getByRole("textbox", { name: "주소", exact: true }).fill("서울특별시 종로구 대학로 1");
  await page.getByRole("textbox", { name: "소개" }).fill("열두 달을 함께 건너온 사람들의 이야기입니다.");
  await page.getByLabel("포스터 파일").setInputFiles({ name: "poster.png", mimeType: "image/png", buffer: await page.screenshot() });
  await page.getByRole("button", { name: "자르기" }).click();
  await next("회차");

  await page.getByText("회차형", { exact: true }).click();
  await page.getByRole("button", { name: "회차 추가" }).click();
  const sessionDialog = page.getByRole("dialog", { name: "회차 추가" });
  await sessionDialog.getByLabel("날짜").fill(daysFromToday(30));
  await sessionDialog.getByLabel("시작").fill("19:30");
  await sessionDialog.getByRole("button", { name: "추가하기" }).click();
  await expect(page.getByRole("table", { name: "회차 목록" })).toContainText("19:30");
  await next("좌석·구역");

  await page.getByRole("button", { name: "블록 추가" }).click();
  await page.getByRole("dialog", { name: "블록 추가" }).getByRole("button", { name: "추가하기" }).click();
  await page.getByRole("button", { name: "구역 추가" }).click();
  const zoneDialog = page.getByRole("dialog", { name: "구역 추가" });
  await zoneDialog.getByLabel("이름").fill("R석");
  await zoneDialog.getByLabel("기본가 (원)").fill("30000");
  await zoneDialog.getByRole("button", { name: "추가하기" }).click();
  await page.getByRole("button", { name: /^블록 1 블록/ }).click();
  await page.getByRole("button", { name: "좌석 모두 고르기" }).click();
  await page.getByRole("radio", { name: "R석" }).click();
  await expect(page.getByRole("region", { name: "구역", exact: true })).toContainText("전체100석");
  await next("가격·할인");
  await expect(page.getByLabel("R석 기본가 (원)")).toHaveValue("30,000");
  await next("판매 설정");
  await expect(page.getByRole("heading", { name: "판매 설정" })).toBeVisible();
  await next("입구·검표");
  await page.getByRole("button", { name: "입구 추가" }).click();
  const entranceDialog = page.getByRole("dialog", { name: "입구 추가" });
  await entranceDialog.getByLabel("입구 이름").fill("정문");
  await entranceDialog.getByRole("button", { name: "추가하기" }).click();
  await expect(page.getByText("정문", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "검표 계정 만들기" }).click();
  await expect(page.getByText("비밀번호는 지금만 보입니다")).toBeVisible();
  const checkinAccount = {
    loginId: await page.getByRole("textbox", { name: "아이디" }).inputValue(),
    password: await page.getByRole("textbox", { name: "비밀번호" }).inputValue(),
  };
  await next("검토");

  await expect(page.getByText("빠진 것이 없습니다")).toBeVisible();
  await page.getByRole("button", { name: "판매 시작", exact: true }).click();
  await page.getByRole("button", { name: "판매 시작하기" }).click();
  await expect(page.getByRole("row", { name: eventTitle })).toContainText("판매 중");
  return checkinAccount;
}

async function signUpAudienceAndLogIn(page: Page) {
  await page.getByRole("link", { name: "회원가입" }).click();
  await page.getByRole("textbox", { name: "이름" }).fill(audience.name);
  await page.getByRole("textbox", { name: "생년월일" }).fill("19980402");
  await page.getByRole("textbox", { name: "휴대폰" }).fill(audience.phoneNumber);
  await page.getByRole("textbox", { name: "이메일" }).fill(audience.email);
  await page.getByRole("textbox", { name: "비밀번호" }).fill(PASSWORD);
  await page.getByRole("checkbox", { name: "필수 항목 모두 동의" }).check();
  await page.getByRole("button", { name: "가입하기" }).click();
  await expect(page.getByText("인증 메일을 보냈습니다")).toBeVisible();

  await page.goto(await linkInLastMail(audience.email, "/verify-email"));
  await expect(page.getByText("이메일 인증이 끝났습니다")).toBeVisible();
  await page.getByRole("link", { name: "로그인" }).click();
  await logIn(page, audience.email, PASSWORD);
}

async function chooseTwoSeats(page: Page) {
  await page.getByRole("radio", { name: /19:30/ }).check();
  await page.getByRole("button", { name: "좌석 선택" }).click();
  const seatMap = page.getByRole("group", { name: /^좌석 배치도/ });
  await seatMap.getByRole("button", { name: /R석/ }).first().press("Enter");
  await expect(page.getByText("선택한 좌석 1석")).toBeVisible();
  await seatMap.getByRole("button", { name: /R석/, pressed: false }).first().press("Enter");
  await expect(page.getByText("선택한 좌석 2석")).toBeVisible();
  await page.getByRole("link", { name: "다음 (2석)" }).click();
}

/** 결제창은 가짜 결제 서버(tools/fake-toss)가 대신한다 */
async function pay(page: Page) {
  await expect(page.getByRole("heading", { name: "예매자 정보" })).toBeVisible();
  for (const consent of await page.getByRole("checkbox").all()) {
    await consent.check();
  }
  await page.getByRole("button", { name: "60,000원 결제하기" }).click();
  await page.getByRole("button", { name: "승인", exact: true }).click();
  await expect(page.getByRole("heading", { name: "예매가 완료되었습니다" })).toBeVisible();
}

async function pauseAndResumeSales(page: Page) {
  await page.getByRole("button", { name: "중단 · 변경" }).click();
  await page.getByRole("button", { name: /^판매 중단/ }).click();
  await page.getByRole("textbox", { name: "사유 (선택)" }).fill("음향 장비를 점검하고 있습니다");
  await page.getByRole("dialog").getByRole("button", { name: "판매 중단" }).click();
  await expect(page.getByText(/음향 장비를 점검하고 있습니다 · /)).toBeVisible();
  await page.getByRole("button", { name: "판매 재개" }).click();
  await expect(page.getByText(/음향 장비를 점검하고 있습니다 · /)).toBeHidden();
}

async function renameEvent(page: Page, title: string) {
  await page.getByRole("link", { name: "설정", exact: true }).click();
  await expect(page.getByRole("textbox", { name: "장소" })).toBeDisabled();
  await page.getByRole("textbox", { name: "제목" }).fill(title);
  await page.getByRole("button", { name: "변경 저장" }).click();

  const dialog = page.getByRole("dialog", { name: "변경 사항을 예매자에게 알릴까요?" });
  await expect(dialog).toContainText("예매자 1명에게");
  await page.keyboard.press("Escape");
  await page.keyboard.press("Escape");
  await expect(dialog).toBeVisible();
  await dialog.getByRole("button", { name: "알리기" }).click();
  await expect(page.getByRole("heading", { name: title })).toBeVisible();
}

async function reportEvent(page: Page) {
  await page.goto("/");
  await page.getByRole("link", { name: new RegExp(eventTitle) }).click();
  await page.getByRole("link", { name: "이 행사 신고하기" }).click();
  await page.getByRole("radio", { name: "허위 정보" }).check();
  await page.getByRole("button", { name: "신고하기" }).click();
  await expect(page.getByText("신고를 접수했습니다")).toBeVisible();
}

async function requestCorrection(page: Page) {
  await page.goto("/admin");
  await page.getByRole("link", { name: new RegExp(eventTitle) }).click();
  await page.getByRole("radio", { name: "수정 요청" }).check();
  await page.getByRole("combobox", { name: "고칠 곳" }).selectOption("소개");
  await page.getByRole("textbox", { name: "요청 내용" }).fill("출연 배우 이름을 고쳐 주세요");
  await page.getByRole("button", { name: "수정 요청 보내기" }).click();
  await expect(page.getByText("주최자에게 수정을 요청했습니다")).toBeVisible();
}

async function confirmCorrection(page: Page) {
  await page.goto("/admin");
  await page.getByRole("link", { name: new RegExp(eventTitle) }).click();
  await page.getByRole("checkbox", { name: "요청한 내용이 고쳐졌습니다" }).check();
  await page.getByRole("button", { name: "확인 완료" }).click();
  await expect(page).toHaveURL(/\/admin$/);
}

/** 맨 뒤 열은 관객이 아직 사지 않았다 */
async function excludeLastRow(page: Page) {
  await page.getByRole("link", { name: "관계자석 정하기" }).click();
  await page.getByRole("button", { name: "블록 1 10열 고르기" }).click();
  await page.getByRole("switch", { name: "판매 제외 (관계자석)" }).click();
  await expect(page.getByText("자물쇠는 관계자석 10")).toBeVisible();
  await page.getByRole("link", { name: "관계자석 · 초대권" }).click();
}

/** 발권하고 받는 사람에게 보낼 링크를 돌려준다 */
async function issueGroupInvitation(page: Page): Promise<string> {
  await page.getByRole("link", { name: "초대권 발권" }).click();
  await page.getByRole("radio", { name: /단체 초대/ }).check();
  await page.getByRole("textbox", { name: "받는 사람 / 용도" }).fill("극단 후원회");
  await page.getByRole("button", { name: "한 장 더하기" }).click();
  await expect(page.getByText("선택: 10열 1–2번")).toBeVisible();
  const issuing = page.waitForResponse((response) => response.url().endsWith("/invitations") && response.request().method() === "POST");
  await page.getByRole("button", { name: "2장 발권" }).click();
  const { invitations } = await (await issuing).json();
  await expect(page.getByRole("heading", { name: "초대권 2장을 발권했습니다" })).toBeVisible();
  await page.getByRole("button", { name: "목록으로" }).click();
  await expect(page.getByRole("row", { name: /극단 후원회/ })).toContainText("R석 10열 1–2번");
  return invitations[0].link;
}

async function requestQrReissue(page: Page) {
  await page.goto("/tickets");
  await page.getByRole("link", { name: "QR 재발행 신청" }).click();
  await expect(page.getByRole("checkbox")).toHaveCount(2);
  for (const ticket of await page.getByRole("checkbox").all()) {
    await ticket.check();
  }
  await page.getByRole("radio", { name: "티켓이 외부에 유출됨" }).check();
  await page.getByRole("button", { name: "재발행 신청" }).click();
  await expect(page.getByText("QR 재발행을 신청했습니다")).toBeVisible();
}

async function reissueQr(page: Page) {
  await page.goto("/admin");
  await page.getByRole("link", { name: new RegExp(eventTitle) }).click();
  await page.getByRole("button", { name: "2장 재발행" }).click();
  await expect(page.getByText("2장의 QR을 재발행했습니다")).toBeVisible();
}

async function changeOneSeat(page: Page) {
  await page.goto("/tickets");
  await page.getByRole("link", { name: "좌석·회차 변경" }).click();
  await page.getByRole("checkbox").first().check();
  await page.getByRole("button", { name: "새 좌석 1석 고르기" }).click();
  const seatMap = page.getByRole("group", { name: /^좌석 배치도/ });
  await seatMap.getByRole("button", { name: /R석/, disabled: false }).last().press("Enter");
  await expect(page.getByText("선택한 좌석 1 / 1석")).toBeVisible();
  await page.getByRole("link", { name: "다음 (1석)" }).click();

  // 30일 뒤 공연이라 공제가 없고, 같은 구역이라 더 내거나 돌려받을 돈도 없다
  await expect(page.getByText("더 내거나 돌려받을 돈")).toBeVisible();
  for (const consent of await page.getByRole("checkbox").all()) {
    await consent.check();
  }
  await page.getByRole("button", { name: "변경 확정" }).click();
  await page.getByRole("button", { name: "승인", exact: true }).click();
  await expect(page.getByRole("heading", { name: "내 티켓" })).toBeVisible();
}

async function cancelAll(page: Page) {
  await page.getByRole("link", { name: "취소", exact: true }).click();
  await expect(page.getByRole("checkbox")).toHaveCount(2);
  for (const ticket of await page.getByRole("checkbox").all()) {
    await ticket.check();
  }
  await page.getByRole("button", { name: "2장 취소 · 60,000원 환불" }).click();
  await page.getByRole("button", { name: "환불받기" }).click();
  await expect(page.getByText("2장을 취소했습니다")).toBeVisible();
}

/** 예매 현황에서 그 행사의 하나뿐인 회차 메뉴를 연다 */
async function openSessionMenu(page: Page) {
  await page.goto("/organizer");
  await page.getByRole("link", { name: eventTitle }).click();
  await page.getByRole("table", { name: "회차별 판매" }).getByRole("button", { name: /회차 메뉴$/ }).click();
}

async function requestPostponement(page: Page, date: string) {
  await openSessionMenu(page);
  await page.getByRole("link", { name: "연기 신청" }).click();
  await expect(page.getByText("옮겨지는 티켓")).toBeVisible();
  await page.getByLabel("새 날짜").fill(date);
  await page.getByRole("textbox", { name: "사유 (예매자에게 전달됩니다)" }).fill("극장 설비 고장으로 일주일 미룹니다.");
  await page.getByRole("button", { name: "관리자에게 신청" }).click();
  await expect(page.getByText("연기 승인을 기다리고 있습니다")).toBeVisible();
}

/** 새 배치도는 블록 하나, 네 줄 열 칸이다 */
async function requestVenueChange(page: Page) {
  await page.goto("/organizer");
  await page.getByRole("link", { name: eventTitle }).click();
  await page.getByRole("button", { name: "중단 · 변경" }).click();
  await page.getByRole("link", { name: /^장소 변경 신청/ }).click();
  await page.getByRole("radio", { name: /좌석 배치가 다릅니다/ }).check();
  await page.getByRole("button", { name: "배치도 그리기" }).click();

  await page.getByRole("button", { name: /^블록 1 블록/ }).click();
  await page.getByRole("button", { name: "고른 블록 지우기" }).click();
  await page.getByRole("dialog").getByRole("button", { name: "블록 지우기" }).click();
  await page.getByRole("button", { name: "블록 추가" }).click();
  const blockDialog = page.getByRole("dialog", { name: "블록 추가" });
  await blockDialog.getByLabel("블록 이름 (선택)").fill("물결홀");
  await blockDialog.getByLabel("행 (가로줄 수)").fill("4");
  await blockDialog.getByRole("button", { name: "추가하기" }).click();
  await page.getByRole("button", { name: /^물결홀 블록/ }).click();
  await page.getByRole("button", { name: "좌석 모두 고르기" }).click();
  await page.getByRole("radio", { name: "R석" }).click();
  await expect(page.getByRole("region", { name: "구역", exact: true })).toContainText("전체40석");
  await page.getByRole("button", { name: "장소 변경으로 돌아가기" }).click();

  // 관객 한 건과 초대권 한 건
  await expect(page.getByRole("table", { name: "좌석 재배정" }).getByRole("row")).toHaveCount(3);
  await page.getByRole("textbox", { name: "새 장소" }).fill("소극장 물결");
  await page.getByRole("textbox", { name: "주소", exact: true }).fill("서울특별시 종로구 대학로 12");
  await page.getByRole("textbox", { name: "사유 (예매자에게 전달됩니다)" }).fill("극장 설비를 고칠 수 없어 가까운 극장으로 옮깁니다.");
  await page.getByRole("button", { name: "관리자에게 신청" }).click();
  await expect(page.getByText("장소 변경 승인을 기다리고 있습니다")).toBeVisible();
}

async function approveChange(page: Page, kind: string) {
  await page.goto("/admin");
  await page.getByRole("link", { name: new RegExp(`${eventTitle}.*${kind}`) }).click();
  await expect(page.getByRole("heading", { name: `${kind} 승인` })).toBeVisible();
  await page.getByRole("button", { name: "승인", exact: true }).click();
  await page.getByRole("button", { name: "승인하기" }).click();
  await expect(page.getByText(/승인했습니다/)).toBeVisible();
}

async function cancelLastSession(page: Page, title: string) {
  await openSessionMenu(page);
  await page.getByRole("link", { name: "회차 취소" }).click();
  await page.getByRole("button", { name: "그래도 취소하기" }).click();
  await expect(page.getByText(/행사도 취소됩니다/)).toBeVisible();
  await page.getByLabel("확인을 위해 행사 이름을 적어 주세요").fill(title);
  await page.getByRole("dialog").getByRole("button", { name: "회차 취소" }).click();
  await expect(page.getByText("회차를 취소했습니다")).toBeVisible();
}

/** 2027-01-30 → 1/30 */
function monthDay(date: string): string {
  const [, month, day] = date.split("-").map(Number);
  return `${month}/${day}`;
}

function daysFromToday(days: number): string {
  return new Date(Date.now() + days * 24 * 60 * 60 * 1000).toLocaleDateString("sv-SE", { timeZone: "Asia/Seoul" });
}
