import { defineConfig } from "@playwright/test";
import { API_LOG_FILE, FIRST_ADMIN } from "./e2e/support/environment";

/** 화면, API 서버, 가짜 결제 서버를 함께 띄우고 실제 브라우저로 도는 테스트. 띄우기 전에 할 일은 e2e/README.md */
export default defineConfig({
  testDir: "./e2e",
  outputDir: "./test-results",
  // 가입부터 입장권까지 한 번에 이어 가는 흐름이라 넉넉히 기다린다
  timeout: 180_000,
  expect: { timeout: 15_000 },
  forbidOnly: !!process.env.CI,
  workers: 1,
  reporter: process.env.CI ? [["list"], ["github"]] : "list",
  use: {
    baseURL: "http://localhost:3000",
    locale: "ko-KR",
    timezoneId: "Asia/Seoul",
    screenshot: "only-on-failure",
    trace: "retain-on-failure",
  },
  webServer: [
    {
      name: "api",
      command: "java -jar ../app-api/build/libs/app-api.jar",
      url: "http://localhost:8080/actuator/health",
      timeout: 120_000,
      env: {
        LOGGING_FILE_NAME: API_LOG_FILE,
        FIRST_SUPER_ADMIN_EMAIL: FIRST_ADMIN.email,
        FIRST_SUPER_ADMIN_PASSWORD: FIRST_ADMIN.password,
        TOSS_API_BASE_URL: "http://localhost:4100",
      },
    },
    {
      name: "fake-toss",
      command: "node ../tools/fake-toss/server.mjs",
      url: "http://localhost:4100/v2/standard",
    },
    {
      name: "web",
      command: "npm run start",
      url: "http://localhost:3000",
      env: { TOSS_CLIENT_KEY: "test_ck_local", TOSS_SDK_URL: "http://localhost:4100/v2/standard" },
    },
  ],
});
