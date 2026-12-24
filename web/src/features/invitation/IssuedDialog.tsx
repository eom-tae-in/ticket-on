"use client";

import { Copy } from "lucide-react";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import type { Delivery, IssuedInvitation } from "./invitationApi";
import { DELIVERY_NAMES } from "./invitationText";
import { useCopyLink } from "./useCopyLink";

type IssuedDialogProps = {
  delivery: Delivery;
  invitations: readonly IssuedInvitation[];
  onIssueMore: () => void;
  onClose: () => void;
};

/** 발권한 뒤 — 받는 사람마다 링크를 복사한다 */
export function IssuedDialog({ delivery, invitations, onIssueMore, onClose }: IssuedDialogProps) {
  const copyLink = useCopyLink();
  const ticketCount = invitations.reduce((count, invitation) => count + invitation.ticketCount, 0);

  return (
    <Dialog
      open
      title={`초대권 ${ticketCount}장을 발권했습니다`}
      onClose={onClose}
      actions={
        <>
          <Button variant="secondary" size="medium" onClick={onIssueMore}>
            더 발권하기
          </Button>
          <Button size="medium" onClick={onClose}>
            목록으로
          </Button>
        </>
      }
    >
      <p>
        {delivery === "COPY_LINK" ? "링크를 복사해 받는 분께 보내 주세요." : `${DELIVERY_NAMES[delivery]}로 링크를 보냈습니다.`} 링크는 목록에서 언제든 다시
        복사할 수 있습니다.
      </p>
      <ul className="mt-sm flex max-h-[280px] flex-col overflow-y-auto">
        {invitations.map(({ invitationId, recipient, ticketCount: ofInvitation, link }) => (
          <li key={invitationId} className="flex items-center justify-between gap-md border-t border-border-subtle py-2xs">
            <span className="min-w-0 truncate text-label-medium text-text-primary">
              {recipient}
              {ofInvitation > 1 && ` · ${ofInvitation}장`}
            </span>
            <Button
              variant="tertiary"
              size="medium"
              aria-label={`${recipient} 링크 복사`}
              leadingIcon={<Copy aria-hidden className="size-icon-md" />}
              onClick={() => copyLink(link)}
            >
              링크 복사
            </Button>
          </li>
        ))}
      </ul>
    </Dialog>
  );
}
