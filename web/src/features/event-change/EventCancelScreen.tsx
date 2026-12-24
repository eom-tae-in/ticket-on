"use client";

import { useQuery } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { eventPartKey, type EventPath } from "@/shared/event/organizerEventApi";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatNumber } from "@/shared/lib/money";
import { bookingStatusPage } from "@/shared/navigation/organizerPages";
import { Banner } from "@/shared/ui/Banner";
import { CancelForm } from "./CancelForm";
import { cancelEvent, getEventCancellation } from "./eventChangeApi";
import { EventChangePage } from "./EventChangePage";
import { useFinishChange } from "./useFinishChange";

/** 행사 취소 — 아직 시작하지 않은 회차를 모두 취소한다 */
export function EventCancelScreen({ path }: { path: EventPath }) {
  const router = useRouter();
  const finish = useFinishChange(path);
  const cancellation = useQuery({
    queryKey: [...eventPartKey(path, "changes"), "event-cancellation"],
    queryFn: () => getEventCancellation(path),
    refetchOnMount: "always",
  });
  const { data } = cancellation;

  return (
    <EventChangePage
      path={path}
      title="행사 취소"
      description={data && `아직 시작하지 않은 ${data.cancelledSessions}회차 · 티켓 ${formatNumber(data.impact.tickets)}장`}
    >
      <QueryView query={cancellation}>
        {({ impact, eventTitle, performedSessions }) => (
          <Card>
            <Banner tone="danger" title={impact.bookers > 0 ? `예매자 ${formatNumber(impact.bookers)}명이 모두 환불됩니다` : "행사가 취소됩니다"}>
              되돌릴 수 없습니다.
              {performedSessions > 0 && ` 이미 공연한 ${performedSessions}회차는 그대로 정산됩니다.`}
              {impact.invitationTickets > 0 && ` 초대권 ${formatNumber(impact.invitationTickets)}장도 못 쓰게 됩니다.`}
            </Banner>
            <CancelForm
              impact={impact}
              eventTitle={eventTitle}
              submitLabel="행사 취소"
              onSubmit={async (request) => {
                await cancelEvent(path, request);
                finish("행사를 취소했습니다");
              }}
              onClose={() => router.push(bookingStatusPage(path.organizerId, path.eventId))}
            />
          </Card>
        )}
      </QueryView>
    </EventChangePage>
  );
}
