import type { components } from "./schema";

export type ErrorResponse = components["schemas"]["ErrorResponse"];

/** 서버까지 닿지 못했거나 서버가 문구를 주지 못했을 때만 쓰는 문구. 나머지는 서버가 준 문구를 그대로 보인다 */
export const CONNECTION_FAILED_MESSAGE = "연결하지 못했습니다. 인터넷 연결을 확인하고 다시 시도해 주세요.";
export const SERVER_FAILED_MESSAGE = "일시적인 오류가 발생했습니다. 잠시 후 다시 시도해 주세요.";

/**
 * 서버가 거절했거나 서버에 닿지 못한 요청. message는 화면에 그대로 보이는 문구다.
 */
export class ApiError extends Error {
  constructor(
    message: string,
    /** HTTP 상태. 서버에 닿지 못했으면 0 */
    readonly status: number,
    /** 서버의 오류 코드. 화면은 이것으로 갈래를 나눈다. 서버가 주지 않았으면 빈 글자 */
    readonly code: string,
    /** 칸마다 보일 문구 — 칸 이름은 요청의 칸 이름과 같다 */
    readonly fieldErrors: Readonly<Record<string, string>>,
    /** 서버가 준 답 그대로. 오류 코드마다 더 담아 주는 것이 있을 때 읽는다 */
    readonly body?: ErrorResponse,
  ) {
    super(message);
    this.name = "ApiError";
  }

  static from(status: number, body: unknown): ApiError {
    if (!isErrorResponse(body)) {
      return new ApiError(SERVER_FAILED_MESSAGE, status, "", {});
    }
    const fieldErrors: Record<string, string> = {};
    for (const { field, message } of body.fieldErrors) {
      fieldErrors[field] ??= message;
    }
    return new ApiError(body.message, status, body.code, fieldErrors, body);
  }

  /** 서버에 보낼 수 없는 칸 — 보낼 대상을 고르지 않은 것처럼 요청이 되지 않을 때 */
  static ofField(field: string, message: string): ApiError {
    return new ApiError(message, 0, "", { [field]: message });
  }

  static connectionFailed(): ApiError {
    return new ApiError(CONNECTION_FAILED_MESSAGE, 0, "", {});
  }
}

function isErrorResponse(body: unknown): body is ErrorResponse {
  return typeof body === "object" && body !== null && "code" in body && "message" in body && "fieldErrors" in body;
}
