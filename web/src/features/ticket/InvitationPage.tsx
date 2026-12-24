import { Ban } from "lucide-react";
import { ApiError } from "@/shared/api/ApiError";
import { call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import { serverApi } from "@/shared/api/serverApi";
import { EmptyState } from "@/shared/ui/EmptyState";
import { InvitationTickets } from "./InvitationTickets";
import { LinkPage } from "./LinkPage";

type InvitationLink = components["schemas"]["InvitationPageResponse"];

/** 초대권 링크 — 로그인 없이 열린다. 현장에서 느린 연결로 열어도 QR이 바로 보이게 서버에서 그린다 */
export async function InvitationPage({ linkKey }: { linkKey: string }) {
  const link = await loadInvitation(linkKey);
  return (
    <LinkPage badge="초대권">
      {"invitation" in link && link.invitation ? (
        <InvitationTickets invitation={link.invitation} />
      ) : (
        <div className="my-auto">
          <EmptyState
            icon={Ban}
            title={("message" in link ? link.message : link.invalid?.title) ?? ""}
            description={"invalid" in link ? link.invalid?.guidance : undefined}
          />
        </div>
      )}
    </LinkPage>
  );
}

/** 회수된 까닭은 답에 들어 있다. 아무 초대권도 가리키지 않는 주소면 서버의 문구만 온다 */
async function loadInvitation(linkKey: string): Promise<InvitationLink | { message: string }> {
  const api = await serverApi();
  try {
    return await call(api.GET("/api/public/invitations/{linkKey}", { params: { path: { linkKey } } }), { loginOptional: true });
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      return { message: error.message };
    }
    throw error;
  }
}
