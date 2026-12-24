import { areaOfApiPath } from "./area";
import type { components } from "./schema";

type CsrfToken = components["schemas"]["CsrfTokenResponse"];

const SAFE_METHODS = ["GET", "HEAD", "OPTIONS"];
/** 로그인하거나 로그아웃하면 서버가 토큰을 버린다. 카카오·구글 가입도 바로 로그인된다 */
const TOKEN_CHANGING_PATHS = [/^\/api\/auth\/[^/]+\/(login|logout)$/, /^\/api\/auth\/audience\/oauth2\/signup$/];

/** 토큰을 주는 주소마다 받아 둔 토큰. 동시에 여러 요청을 보내도 한 번만 받는다 */
const tokens = new Map<string, Promise<CsrfToken>>();

/**
 * 상태를 바꾸는 요청에 CSRF 토큰을 싣는 fetch.
 *
 * 토큰은 처음 필요할 때 받는다. 받으면 서버에 세션이 생기므로, 보기만 하는 사람에게는 받지 않는다.
 * 세션이 끝나 토큰이 버려졌으면 403이 온다. 그때는 토큰을 새로 받아 한 번만 다시 보낸다. 막힌 요청은 서버에 반영되지 않아 다시 보내도 된다.
 */
export async function csrfFetch(request: Request): Promise<Response> {
  if (SAFE_METHODS.includes(request.method)) {
    return fetch(request);
  }
  const path = new URL(request.url).pathname;
  const source = tokenSourceOf(path);
  const retry = request.clone();

  let response = await sendWithToken(request, source);
  if (response.status === 403) {
    tokens.delete(source);
    response = await sendWithToken(retry, source);
  }
  if (TOKEN_CHANGING_PATHS.some((pattern) => pattern.test(path))) {
    tokens.clear();
  }
  return response;
}

/**
 * 그 요청에 쓸 토큰을 주는 주소. 검표 화면(/api/checkin)은 검표 계정과 운영진이 함께 써서, 지금 로그인한 쪽의 토큰을 주는 주소가 따로 있다.
 */
function tokenSourceOf(path: string): string {
  return path.startsWith("/api/checkin/") ? "/api/checkin/csrf-token" : `/api/auth/${areaOfApiPath(path)}/csrf-token`;
}

async function sendWithToken(request: Request, source: string): Promise<Response> {
  const { headerName, token } = await tokenOf(source);
  request.headers.set(headerName, token);
  return fetch(request);
}

function tokenOf(source: string): Promise<CsrfToken> {
  const existing = tokens.get(source);
  if (existing) {
    return existing;
  }
  const issued = issueToken(source);
  tokens.set(source, issued);
  issued.catch(() => tokens.delete(source));
  return issued;
}

async function issueToken(source: string): Promise<CsrfToken> {
  const response = await fetch(source, { cache: "no-store" });
  if (!response.ok) {
    throw new Error(`CSRF 토큰을 받지 못했습니다 (${response.status})`);
  }
  return response.json();
}
