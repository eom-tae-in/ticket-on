"use client";

import { useQueryClient } from "@tanstack/react-query";
import { eventPartKey, type EventPath } from "@/shared/event/organizerEventApi";
import { useAction } from "@/shared/lib/useAction";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { confirmDirectNotice, type DirectNotice } from "./invitationApi";

/** 링크만 복사해 보내 연락할 수단이 없는 초대권 — 회차가 취소되거나 바뀐 것을 주최자가 직접 알린다 */
export function DirectNotices({ path, notices }: { path: EventPath; notices: readonly DirectNotice[] }) {
  const queryClient = useQueryClient();
  const confirm = useAction(async (noticeId: number) => {
    await confirmDirectNotice({ ...path, noticeId });
    await queryClient.invalidateQueries({ queryKey: eventPartKey(path, "invitations") });
  });

  return (
    <Banner tone="warning" title={`직접 알려야 할 초대권 ${notices.length}건`}>
      <p>링크만 복사해 보낸 초대권이라 연락할 수단이 없습니다. 받는 분께 직접 알려 주세요.</p>
      <ul className="mt-xs flex flex-col">
        {notices.map(({ noticeId, recipient, summary }) => (
          <li key={noticeId} className="flex flex-wrap items-center justify-between gap-x-md">
            <span>
              <strong className="text-label-medium text-text-primary">{recipient}</strong> · {summary}
            </span>
            <Button
              variant="tertiary"
              size="medium"
              pending={confirm.pending}
              aria-label={`${recipient}에게 알렸습니다`}
              onClick={() => confirm.run(noticeId)}
            >
              알렸습니다
            </Button>
          </li>
        ))}
      </ul>
    </Banner>
  );
}
