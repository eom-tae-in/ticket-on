import path from "node:path";

/** API 서버의 로그. 업체를 정하기 전까지 메일을 보내지 않고 여기에 적는다(infra-message) */
export const API_LOG_FILE = path.resolve(__dirname, "../../test-results/servers/api.log");

/** 데이터베이스가 비어 있을 때 서버가 만드는 첫 최고 관리자 */
export const FIRST_ADMIN = {
  email: process.env.FIRST_SUPER_ADMIN_EMAIL || "admin@example.com",
  password: process.env.FIRST_SUPER_ADMIN_PASSWORD || "ticketon1234",
};
