import { areaOfApiPath, type LoginArea } from "./area";
import type { components } from "./schema";

type CsrfToken = components["schemas"]["CsrfTokenResponse"];

const SAFE_METHODS = ["GET", "HEAD", "OPTIONS"];
/** 로그인하거나 로그아웃하면 서버가 토큰을 버린다. 카카오·구글 가입도 바로 로그인된다 */
const TOKEN_CHANGING_PATHS = [/^\/api\/auth\/[^/]+\/(login|logout)$/, /^\/api\/auth\/audience\/oauth2\/signup$/];

/** 영역마다 받아 둔 토큰. 동시에 여러 요청을 보내도 한 번만 받는다 */
const tokens = new Map<LoginArea, Promise<CsrfToken>>();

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
  const area = areaOfApiPath(path);
  const retry = request.clone();

  let response = await sendWithToken(request, area);
  if (response.status === 403) {
    tokens.delete(area);
    response = await sendWithToken(retry, area);
  }
  if (TOKEN_CHANGING_PATHS.some((pattern) => pattern.test(path))) {
    tokens.delete(area);
  }
  return response;
}

async function sendWithToken(request: Request, area: LoginArea): Promise<Response> {
  const { headerName, token } = await tokenOf(area);
  request.headers.set(headerName, token);
  return fetch(request);
}

function tokenOf(area: LoginArea): Promise<CsrfToken> {
  const existing = tokens.get(area);
  if (existing) {
    return existing;
  }
  const issued = issueToken(area);
  tokens.set(area, issued);
  issued.catch(() => tokens.delete(area));
  return issued;
}

async function issueToken(area: LoginArea): Promise<CsrfToken> {
  const response = await fetch(`/api/auth/${area}/csrf-token`, { cache: "no-store" });
  if (!response.ok) {
    throw new Error(`CSRF 토큰을 받지 못했습니다 (${response.status})`);
  }
  return response.json();
}
