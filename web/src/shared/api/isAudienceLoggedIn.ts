import { ApiError } from "./ApiError";
import { call } from "./client";
import { serverApi } from "./serverApi";

/** 보는 사람이 관객으로 로그인했는지. 서버에서 그리는 화면이 로그인 화면으로 보낼지 정할 때 쓴다 */
export async function isAudienceLoggedIn(): Promise<boolean> {
  try {
    await call((await serverApi()).GET("/api/audience/account"), { loginOptional: true });
    return true;
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return false;
    }
    throw error;
  }
}
