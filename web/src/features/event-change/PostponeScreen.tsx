"use client";

import { useQuery } from "@tanstack/react-query";
import { eventPartKey } from "@/shared/event/organizerEventApi";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { textOf } from "@/shared/lib/fieldValues";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { bookingStatusPage } from "@/shared/navigation/organizerPages";
import { Banner } from "@/shared/ui/Banner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TextArea } from "@/shared/ui/TextArea";
import { getPostponementForm, requestPostponement, type PostponementForm, type SessionPath } from "./eventChangeApi";
import { EventChangePage } from "./EventChangePage";
import { SessionTimeFields } from "./SessionTimeFields";
import { useFinishChange } from "./useFinishChange";

/** 연기 신청 — 관리자가 승인하면 자리와 QR은 그대로 날짜만 옮겨진다 */
export function PostponeScreen({ path }: { path: SessionPath }) {
  const form = useQuery({
    queryKey: [...eventPartKey(path, "changes"), "postponement", path.sessionId],
    queryFn: () => getPostponementForm(path),
    refetchOnMount: "always",
  });
  const session = form.data && formatSession(form.data.current);

  return (
    <EventChangePage
      path={path}
      title="연기 신청"
      session={session}
      description={form.data && `${session} 회차 · 예매 ${formatNumber(form.data.bookingTickets)}장`}
    >
      <QueryView query={form}>{(loaded) => <PostponeForm path={path} form={loaded} />}</QueryView>
    </EventChangePage>
  );
}

function PostponeForm({ path, form: { current, bookingTickets, invitationTickets, alreadyPending } }: { path: SessionPath; form: PostponementForm }) {
  const finish = useFinishChange(path);
  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    await requestPostponement(path, {
      date: textOf(values, "date"),
      startTime: textOf(values, "startTime") || null,
      endTime: textOf(values, "endTime") || null,
      reason: textOf(values, "reason"),
    });
    finish("연기를 신청했습니다");
  });

  return (
    <Card>
      <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-col gap-md">
        <SessionTimeFields current={current} fieldErrors={fieldErrors} />
        <TextArea label="사유 (예매자에게 전달됩니다)" name="reason" maxLength={200} error={fieldErrors.reason} />
        <dl className="flex flex-col gap-2xs rounded-lg bg-bg-subtle p-md text-text-primary">
          <SummaryRow label="옮겨지는 티켓">
            {formatNumber(bookingTickets)}장{invitationTickets > 0 && ` · 초대권 ${formatNumber(invitationTickets)}장`}
          </SummaryRow>
          <SummaryRow label="좌석">그대로</SummaryRow>
          <SummaryRow label="예매자가 취소하면">공제 없음</SummaryRow>
        </dl>
        {alreadyPending && <Banner title="이미 승인을 기다리는 신청이 있습니다">바꾸려면 예매 현황에서 거둔 뒤 다시 신청해 주세요.</Banner>}
        <FormError error={formError} />
        <div className="flex justify-end gap-xs">
          <ButtonLink href={bookingStatusPage(path.organizerId, path.eventId)} variant="secondary" size="medium">
            취소
          </ButtonLink>
          <Button type="submit" size="medium" pending={pending} disabled={alreadyPending}>
            관리자에게 신청
          </Button>
        </div>
      </Form>
    </Card>
  );
}
