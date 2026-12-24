import { api, call } from "@/shared/api/client";

/** 암호 보호 행사를 이 브라우저에서 연다 */
export async function unlockEvent(publicAddress: string, password: string): Promise<void> {
  await call(api.POST("/api/public/events/{publicAddress}/unlock", { params: { path: { publicAddress } }, body: { password } }), {
    loginOptional: true,
  });
}
