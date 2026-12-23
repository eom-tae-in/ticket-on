import { beforeEach, describe, expect, it, vi } from "vitest";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { CONNECTION_FAILED_MESSAGE, SERVER_FAILED_MESSAGE } from "./ApiError";

vi.mock("@/shared/navigation/leaveTo", () => ({ leaveTo: vi.fn() }));

type Answer = { status: number; body?: unknown };

/** 받은 요청을 적어 두고 준비한 답을 차례로 준다. 토큰은 받을 때마다 token-1, token-2로 바뀐다 */
function stubServer(...answers: Answer[]) {
  const requests: { method: string; path: string; token: string | null }[] = [];
  let issued = 0;
  vi.stubGlobal("fetch", async (input: Request | string) => {
    // 토큰을 받는 요청만 주소를 글자로 보낸다
    const request = typeof input === "string" ? undefined : input;
    const path = new URL(request?.url ?? String(input), window.location.origin).pathname;
    requests.push({ method: request?.method ?? "GET", path, token: request?.headers.get("X-CSRF-TOKEN") ?? null });
    if (path.endsWith("/csrf-token")) {
      return Response.json({ headerName: "X-CSRF-TOKEN", token: `token-${++issued}` });
    }
    const { status, body } = answers.shift()!;
    const response = new Response(body === undefined ? null : JSON.stringify(body), {
      status,
      headers: { "content-type": "application/json" },
    });
    Object.defineProperty(response, "url", { value: window.location.origin + path });
    return response;
  });
  return requests;
}

const CREDENTIALS = { email: "seoyun@example.com", password: "seoyun1234" };
const REJECTED = { code: "SOME_RULE", message: "서버가 준 문구", fieldErrors: [] };

describe("서버 호출", () => {
  // 받아 둔 토큰이 다음 테스트로 넘어가지 않게 모듈을 새로 읽는다
  beforeEach(() => {
    vi.resetModules();
    vi.mocked(leaveTo).mockClear();
  });

  it("상태를 바꾸는 요청은 그 영역의 토큰을 받아 싣고, 다음 요청에도 같은 토큰을 쓴다", async () => {
    const { api, call } = await import("./client");
    const requests = stubServer({ status: 202 }, { status: 202 });

    await call(api.POST("/api/auth/audience/password-reset-request", { body: { email: CREDENTIALS.email } }));
    await call(api.POST("/api/auth/audience/password-reset-request", { body: { email: CREDENTIALS.email } }));

    expect(requests.map(({ path, token }) => [path, token])).toEqual([
      ["/api/auth/audience/csrf-token", null],
      ["/api/auth/audience/password-reset-request", "token-1"],
      ["/api/auth/audience/password-reset-request", "token-1"],
    ]);
  });

  it("보기만 하는 요청은 토큰을 받지 않는다", async () => {
    const { api, call } = await import("./client");
    const requests = stubServer({ status: 200, body: { nickname: "용감한사슴" } });

    await expect(call(api.GET("/api/auth/staff/random-nickname"))).resolves.toEqual({ nickname: "용감한사슴" });

    expect(requests).toHaveLength(1);
  });

  it("토큰이 버려져 403이 오면 새 토큰으로 한 번만 다시 보낸다", async () => {
    const { api, call } = await import("./client");
    const requests = stubServer({ status: 403, body: REJECTED }, { status: 403, body: REJECTED });

    await expect(call(api.POST("/api/auth/staff/password-reset-request", { body: { email: "a@example.com" } }))).rejects.toMatchObject({
      status: 403,
      message: "서버가 준 문구",
    });

    expect(requests.filter(({ method }) => method === "POST").map(({ token }) => token)).toEqual(["token-1", "token-2"]);
  });

  it("로그인하면 토큰이 바뀌므로 다음 요청 때 새로 받는다", async () => {
    const { api, call } = await import("./client");
    const requests = stubServer({ status: 200, body: { returnPath: "/" } }, { status: 202 });

    await call(api.POST("/api/auth/audience/login", { body: CREDENTIALS }));
    await call(api.POST("/api/auth/audience/password-reset-request", { body: { email: CREDENTIALS.email } }));

    expect(requests.at(-1)?.token).toBe("token-2");
  });

  it("칸마다 난 오류를 칸 이름으로 찾을 수 있게 준다", async () => {
    const { api, call } = await import("./client");
    stubServer({
      status: 400,
      body: { code: "INVALID_INPUT", message: "입력한 내용을 다시 확인해 주세요.", fieldErrors: [{ field: "email", message: "이메일을 입력해 주세요." }] },
    });

    await expect(call(api.POST("/api/auth/audience/login", { body: CREDENTIALS }))).rejects.toMatchObject({
      code: "INVALID_INPUT",
      fieldErrors: { email: "이메일을 입력해 주세요." },
    });
  });

  it("로그인이 필요하면 그 영역의 로그인 화면으로 보내고, 로그인 없이도 쓰는 화면이면 오류로 준다", async () => {
    const { api, call } = await import("./client");
    window.history.replaceState(null, "", "/tickets?tab=past");
    stubServer({ status: 401, body: REJECTED }, { status: 401, body: REJECTED });

    await call(api.GET("/api/auth/audience/oauth2/result"));
    expect(leaveTo).toHaveBeenCalledWith("/login?returnPath=%2Ftickets%3Ftab%3Dpast");

    await expect(call(api.GET("/api/auth/audience/oauth2/result"), { loginOptional: true })).rejects.toMatchObject({ status: 401 });
    expect(leaveTo).toHaveBeenCalledTimes(1);
  });

  it("서버에 닿지 못했거나 서버가 문구를 주지 못했으면 미리 정한 문구를 쓴다", async () => {
    const { api, call } = await import("./client");
    vi.stubGlobal("fetch", async () => {
      throw new TypeError("Failed to fetch");
    });
    await expect(call(api.GET("/api/auth/staff/random-nickname"))).rejects.toMatchObject({ message: CONNECTION_FAILED_MESSAGE });

    stubServer({ status: 502, body: "Bad Gateway" });
    await expect(call(api.GET("/api/auth/staff/random-nickname"))).rejects.toMatchObject({ message: SERVER_FAILED_MESSAGE });
  });
});
