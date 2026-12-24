import { api, call } from "@/shared/api/client";
import type { ReportReason } from "@/shared/event/reportReasons";

/** 암호 보호 행사를 이 브라우저에서 연다 */
export async function unlockEvent(publicAddress: string, password: string): Promise<void> {
  await call(api.POST("/api/public/events/{publicAddress}/unlock", { params: { path: { publicAddress } }, body: { password } }), {
    loginOptional: true,
  });
}

export async function reportEvent(publicAddress: string, report: { reason: ReportReason; content: string | null }): Promise<void> {
  await call(api.POST("/api/audience/events/{publicAddress}/reports", { params: { path: { publicAddress } }, body: report }));
}
