"use client";

import { useQuery } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useState, type ReactNode } from "react";
import { eventPartKey } from "@/shared/event/organizerEventApi";
import { QueryView } from "@/shared/layout/QueryView";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { bookingStatusPage, postponePage } from "@/shared/navigation/organizerPages";
import { Banner } from "@/shared/ui/Banner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { CancelForm } from "./CancelForm";
import { cancelSession, getSessionCancellation, type SessionCancellation, type SessionPath } from "./eventChangeApi";
import { useFinishChange } from "./useFinishChange";

/** 회차 취소 — 먼저 연기와 비교해 보이고, 그래도 취소하겠다고 하면 사유와 확인을 받는다 */
export function SessionCancelDialog({ path }: { path: SessionPath }) {
  const router = useRouter();
  const impact = useQuery({
    queryKey: [...eventPartKey(path, "changes"), "session-cancellation", path.sessionId],
    queryFn: () => getSessionCancellation(path),
    refetchOnMount: "always",
  });
  const [confirming, setConfirming] = useState(false);
  const close = () => router.push(bookingStatusPage(path.organizerId, path.eventId));

  return (
    <Dialog
      open
      title={impact.data ? `${formatSession(impact.data)} 회차를 취소하려고 합니다` : "회차 취소"}
      onClose={close}
      actions={
        !confirming && (
          <>
            {impact.data ? (
              <>
                <ButtonLink href={postponePage(path)} variant="secondary" size="medium">
                  연기 신청으로 가기
                </ButtonLink>
                <Button variant="danger" size="medium" onClick={() => setConfirming(true)}>
                  그래도 취소하기
                </Button>
              </>
            ) : (
              <Button variant="secondary" size="medium" onClick={close}>
                닫기
              </Button>
            )}
          </>
        )
      }
    >
      <QueryView query={impact}>
        {(loaded) => (confirming ? <Confirm path={path} cancellation={loaded} onClose={close} /> : <Comparison cancellation={loaded} />)}
      </QueryView>
    </Dialog>
  );
}

function Comparison({ cancellation: { impact, remainingElsewhere, everyoneCanMove } }: { cancellation: SessionCancellation }) {
  return (
    <div className="flex flex-col gap-md">
      <dl className="rounded-lg bg-bg-subtle p-md text-text-primary">
        <SummaryRow label="이 회차 예매자">
          {formatNumber(impact.bookers)}명 ({formatNumber(impact.tickets)}장)
        </SummaryRow>
        {impact.invitationTickets > 0 && <SummaryRow label="못 쓰게 되는 초대권">{formatNumber(impact.invitationTickets)}장</SummaryRow>}
        <SummaryRow label="다른 회차에 남은 자리 합계">{formatNumber(remainingElsewhere)}석</SummaryRow>
      </dl>
      {impact.tickets > 0 && (
        <p>
          {everyoneCanMove ? "다른 회차에 옮겨 앉을 자리는 있지만, 취소하면 모두 환불됩니다." : "다른 회차로는 전원이 옮길 수 없습니다."} 날짜를
          새로 잡을 수 있다면 연기 신청을 쓰세요. 예매자의 자리가 그대로 옮겨집니다.
        </p>
      )}
      <div className="grid gap-sm md:grid-cols-2">
        <Choice title="연기" lines={["다른 날 열립니다", "같은 자리 그대로", "관리자 승인이 필요합니다", "배상 없음 · 취소하면 공제 면제"]} />
        <Choice title="회차 취소" lines={["아예 열리지 않습니다", "전액 환불 + 10% 배상", "소유자 혼자 할 수 있습니다", "불가항력이면 배상을 보류합니다"]} />
      </div>
    </div>
  );
}

function Choice({ title, lines }: { title: string; lines: readonly string[] }): ReactNode {
  return (
    <section aria-label={title} className="rounded-lg border border-border-default p-md">
      <h3 className="pb-xs text-label-large text-text-primary">{title}</h3>
      <ul className="flex flex-col gap-2xs text-body-small">
        {lines.map((line) => (
          <li key={line}>{line}</li>
        ))}
      </ul>
    </section>
  );
}

function Confirm({ path, cancellation, onClose }: { path: SessionPath; cancellation: SessionCancellation; onClose: () => void }) {
  const finish = useFinishChange(path);
  const { impact, eventTitle, outcome } = cancellation;
  return (
    <div className="flex flex-col gap-md">
      <Banner tone="danger" title={impact.bookers > 0 ? `예매자 ${formatNumber(impact.bookers)}명이 모두 환불됩니다` : "이 회차가 열리지 않습니다"}>
        되돌릴 수 없습니다.
        {outcome === "EVENT_CANCELLED" && " 마지막 남은 회차라 행사도 취소됩니다."}
        {outcome === "EVENT_ENDS" && " 마지막 남은 회차라 행사가 끝납니다. 이미 공연한 회차는 그대로 정산됩니다."}
      </Banner>
      <CancelForm
        impact={impact}
        eventTitle={eventTitle}
        submitLabel="회차 취소"
        onSubmit={async (request) => {
          await cancelSession(path, request);
          finish("회차를 취소했습니다");
        }}
        onClose={onClose}
      />
    </div>
  );
}
