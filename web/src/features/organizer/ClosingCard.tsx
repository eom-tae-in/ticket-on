"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { EVENT_STATUSES } from "@/shared/event/eventStatuses";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatWon } from "@/shared/lib/money";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { Button } from "@/shared/ui/Button";
import { FormDialog } from "@/shared/ui/FormDialog";
import type { Affiliation } from "./organizerApi";
import { ORGANIZER_HOME_PAGE } from "./organizerPages";
import { closeOrganizer, closingKey, getClosing, type OrganizerClosing } from "./settingsApi";

/** 주최자 닫기 — 정산이 끝나지 않은 행사나 미수금이 있으면 까닭을 보이고 막는다(docs/01 "탈퇴와 주최자 닫기") */
export function ClosingCard({ organizer: { organizerId, organizerName } }: { organizer: Affiliation }) {
  const closing = useQuery({ queryKey: closingKey(organizerId), queryFn: () => getClosing(organizerId) });
  const [open, setOpen] = useState(false);

  return (
    <Card title="주최자 닫기" danger>
      <QueryView query={closing}>
        {(data) => (
          <>
            <p className="text-body-medium text-text-secondary">
              {reasonsOf(data)} 닫아도 주최자 페이지와 지난 행사 페이지는 {'"활동 종료"로'} 남습니다.
            </p>
            <div>
              <Button variant="danger" size="medium" disabled={!data.closable} onClick={() => setOpen(true)}>
                주최자 닫기
              </Button>
            </div>
          </>
        )}
      </QueryView>
      {open && (
        <FormDialog
          title={`${organizerName} 주최자를 닫을까요?`}
          submitLabel="주최자 닫기"
          submitVariant="danger"
          onSubmit={async () => {
            await closeOrganizer(organizerId);
            // 소속이 끝나 앞 화면의 값이 모두 옛것이 된다
            await leaveTo(ORGANIZER_HOME_PAGE);
          }}
          onClose={() => setOpen(false)}
        >
          {() => (
            <p>
              나를 포함한 운영진 전원의 소속이 끝나고 새 행사를 만들 수 없습니다. 다시 열려면 신청해 심사를 받아야 합니다. 작성 중이던
              행사는 더는 열 수 없습니다.
            </p>
          )}
        </FormDialog>
      )}
    </Card>
  );
}

function reasonsOf({ closable, unsettledEvents, openReceivable }: OrganizerClosing): string {
  if (closable) {
    return "운영진 전원의 소속이 끝나고 운영자에게 메일로 알립니다.";
  }
  const reasons = [
    unsettledEvents.length > 0 &&
      `정산이 끝나지 않은 행사가 있어 지금은 닫을 수 없습니다 (${unsettledEvents.map(({ title, status }) => `〈${title}〉 ${EVENT_STATUSES[status].name}`).join(", ")}).`,
    openReceivable > 0 && `내지 않은 미수금 ${formatWon(openReceivable)}이 있어 지금은 닫을 수 없습니다.`,
  ];
  return reasons.filter(Boolean).join(" ");
}
