import { CircleX } from "lucide-react";
import { ApiError } from "@/shared/api/ApiError";
import { call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import { serverApi } from "@/shared/api/serverApi";
import { Badge } from "@/shared/ui/Badge";
import { EmptyState } from "@/shared/ui/EmptyState";
import { TicketFaceCard } from "./TicketFaceCard";

type SharedTicket = components["schemas"]["SharedTicketResponse"];

/** 공유받은 티켓 — 로그인 없이 열린다. 현장에서 느린 연결로 열어도 QR이 바로 보이게 서버에서 그린다 */
export async function SharedTicketPage({ qrKey }: { qrKey: string }) {
  const ticket = await loadSharedTicket(qrKey);
  const usable = "face" in ticket && ticket.face;
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-canvas px-xl pb-xl">
      <header className="-mx-2xs flex min-h-[56px] items-center justify-between gap-sm">
        <p className="text-heading-small text-text-primary">
          ticket-<span className="text-text-brand">on</span>
        </p>
        <Badge>공유받은 티켓</Badge>
      </header>
      {usable ? (
        <div className="flex flex-col gap-md pt-md text-center">
          <h1 className="sr-only">공유받은 티켓</h1>
          <TicketFaceCard face={usable} qrKey={qrKey} />
          <p className="text-body-small text-text-secondary">
            가입하지 않아도 이 화면을 입구에서 보여 주면 됩니다. 취소·변경은 예매하신 분만 할 수 있습니다.
          </p>
          <p className="text-caption text-text-secondary">{ticket.transferNotice}</p>
        </div>
      ) : (
        <div className="my-auto">
          <EmptyState
            icon={CircleX}
            title={("message" in ticket ? ticket.message : ticket.invalid?.title) ?? ""}
            description={"invalid" in ticket ? ticket.invalid?.guidance : undefined}
          />
        </div>
      )}
    </main>
  );
}

/** 무효가 된 까닭은 답에 들어 있다. 아무 티켓도 가리키지 않는 주소면 서버의 문구만 온다 */
async function loadSharedTicket(qrKey: string): Promise<SharedTicket | { message: string }> {
  const api = await serverApi();
  try {
    return await call(api.GET("/api/public/shared-tickets/{qrKey}", { params: { path: { qrKey } } }), { loginOptional: true });
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      return { message: error.message };
    }
    throw error;
  }
}
