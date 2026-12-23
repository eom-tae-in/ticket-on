import createClient from "openapi-fetch";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { ApiError } from "./ApiError";
import { areaOfApiPath, loginPageOf } from "./area";
import { csrfFetch } from "./csrfFetch";
import type { paths } from "./schema";

/**
 * 서버 호출. 주소와 값의 타입은 서버 명세에서 만든 schema.d.ts를 따른다.
 *
 * 브라우저에서만 쓴다. 화면에서는 `call(api.POST("/api/…", { body }))`처럼 {@link call}로 감싸 부른다.
 */
export const api = createClient<paths>({
  baseUrl: typeof window === "undefined" ? undefined : window.location.origin,
  fetch: csrfFetch,
});

type Result<Data> = { data?: Data; error?: unknown; response: Response };

type CallOptions = {
  /** 로그인하지 않은 사람도 쓰는 화면이면 true. 401을 로그인 화면으로 보내지 않고 ApiError로 던진다 */
  loginOptional?: boolean;
};

/**
 * 호출 결과에서 값만 꺼낸다. 실패하면 {@link ApiError}를 던진다.
 *
 * 로그인이 필요하다는 답(401)이면 그 영역의 로그인 화면으로 보낸다. 로그인하면 보던 화면으로 돌아온다.
 */
export async function call<Data>(request: Promise<Result<Data>>, { loginOptional = false }: CallOptions = {}): Promise<Data> {
  let result: Result<Data>;
  try {
    result = await request;
  } catch {
    throw ApiError.connectionFailed();
  }
  if (result.response.ok) {
    return result.data as Data;
  }
  if (result.response.status === 401 && !loginOptional) {
    const { pathname, search } = window.location;
    return leaveTo(loginPageOf(areaOfApiPath(new URL(result.response.url).pathname), pathname + search));
  }
  throw ApiError.from(result.response.status, result.error);
}
