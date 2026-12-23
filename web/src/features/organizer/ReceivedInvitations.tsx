"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { formatMonthDay } from "@/shared/lib/koreanTime";
import { Card } from "@/shared/layout/Card";
import { useAction } from "@/shared/lib/useAction";
import { eventsPage } from "@/shared/navigation/organizerPages";
import { Button } from "@/shared/ui/Button";
import { useToast } from "@/shared/ui/Toast";
import { acceptInvitation, declineInvitation, ORGANIZER_HOME_KEY, type ReceivedInvitation } from "./organizerApi";

/** 받은 운영자 초대. 수락하면 바로 그 주최자의 화면으로 간다. 없으면 아무것도 그리지 않는다 */
export function ReceivedInvitations({ invitations }: { invitations: readonly ReceivedInvitation[] }) {
  if (invitations.length === 0) {
    return null;
  }
  return (
    <Card title="받은 초대">
      <ul className="flex flex-col gap-md">
        {invitations.map((invitation) => (
          <Invitation key={invitation.invitationId} invitation={invitation} />
        ))}
      </ul>
    </Card>
  );
}

function Invitation({ invitation }: { invitation: ReceivedInvitation }) {
  const { invitationId, organizerId, organizerName, inviterNickname, invitedAt, expiresAt } = invitation;
  const router = useRouter();
  const queryClient = useQueryClient();
  const showToast = useToast();

  const accept = useAction(async () => {
    try {
      await acceptInvitation(invitationId);
    } finally {
      // 그사이 유효 기간이 지났거나 이미 답한 초대면 목록에서 사라진다
      await queryClient.invalidateQueries({ queryKey: ORGANIZER_HOME_KEY });
    }
    router.push(eventsPage(organizerId));
  });
  const decline = useAction(async () => {
    try {
      await declineInvitation(invitationId);
      showToast(`${organizerName}의 초대를 거절했습니다`);
    } finally {
      await queryClient.invalidateQueries({ queryKey: ORGANIZER_HOME_KEY });
    }
  });

  return (
    <li className="flex flex-wrap items-center justify-between gap-md">
      <div className="flex min-w-0 flex-1 flex-col gap-2xs">
        <p className="text-heading-small text-text-primary">{organizerName} · 운영자로 초대</p>
        <p className="text-body-small text-text-secondary">
          {inviterNickname}(소유자)가 {formatMonthDay(invitedAt)}에 보냄 · {formatMonthDay(expiresAt)}까지 수락할 수 있습니다
        </p>
      </div>
      <div className="flex gap-xs">
        <Button variant="secondary" size="medium" pending={decline.pending} disabled={accept.pending} onClick={() => decline.run()}>
          거절
        </Button>
        <Button size="medium" pending={accept.pending} disabled={decline.pending} onClick={() => accept.run()}>
          수락
        </Button>
      </div>
    </li>
  );
}
