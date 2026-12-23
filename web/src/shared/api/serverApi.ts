import { cookies } from "next/headers";
import { connection } from "next/server";
import createClient from "openapi-fetch";
import type { paths } from "./schema";

/**
 * 서버에서 그리는 화면의 서버 호출. 브라우저의 {@link api}와 달리 API 서버를 바로 부르고, 보는 사람의 쿠키를 함께 보낸다.
 * 바꾸는 요청은 CSRF 토큰이 필요하므로 여기서 보내지 않는다.
 */
export async function serverApi() {
  // 요청이 올 때마다 새로 부른다. 미리 그려 두지 않는다
  await connection();
  return createClient<paths>({
    baseUrl: process.env.API_SERVER_URL,
    headers: { cookie: (await cookies()).toString() },
    cache: "no-store",
  });
}
