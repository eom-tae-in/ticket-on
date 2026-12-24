"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { CONTENT_TARGETS } from "@/shared/event/contentTargets";
import { Breadcrumb } from "@/shared/layout/Breadcrumb";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { TwoColumns } from "@/shared/layout/TwoColumns";
import { formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { formatSession } from "@/shared/lib/sessionTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { eventPreviewPage } from "@/shared/navigation/adminPages";
import { Badge } from "@/shared/ui/Badge";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TextArea } from "@/shared/ui/TextArea";
import { confirmCorrection, eventCorrectionKey, getEventCorrection, requestCorrectionAgain, type EventCorrection } from "./adminReviewApi";
import { formatMoment, Outcome } from "./TaskFrame";
import { useFinishTask } from "./useFinishTask";
import { WORK_QUEUE } from "./workKinds";

/** 수정 완료 확인 — 주최자가 고친 것을 보고 끝내거나 다시 요청한다 (docs/01 "수정 요청") */
export function EventCorrectionReview({ correctionId }: { correctionId: number }) {
  const correction = useQuery({ queryKey: eventCorrectionKey(correctionId), queryFn: () => getEventCorrection(correctionId) });
  return (
    <QueryView query={correction}>
      {(data) => (
        <>
          <PageHeader
            breadcrumb={<Breadcrumb parent={WORK_QUEUE} current="수정 요청" />}
            title={data.eventTitle}
            description={`${data.organizerName} · ${data.fixedAt ? `${formatMoment(data.fixedAt)}에 수정 완료` : "아직 수정 완료를 누르지 않았습니다"}`}
            actions={
              <ButtonLink href={eventPreviewPage(data.publicAddress)} variant="secondary" size="medium">
                행사 화면 보기
              </ButtonLink>
            }
          />
          <TwoColumns main={<Requested correction={data} />} side={<Side correction={data} />} />
        </>
      )}
    </QueryView>
  );
}

function Requested({ correction }: { correction: EventCorrection }) {
  const { requestedAt, dueDate, overdue, target, content, changes } = correction;
  return (
    <Card title="요청한 내용">
      <FactBox>
        <SummaryRow label="요청한 날">{formatMonthDayWeekday(requestedAt)}</SummaryRow>
        <SummaryRow label="기한">
          <span className="inline-flex items-center gap-xs">
            {overdue && <Badge tone="danger">기한 지남</Badge>}
            {formatMonthDayWeekday(dueDate)}
          </span>
        </SummaryRow>
        <SummaryRow label="고칠 곳">{CONTENT_TARGETS[target]}</SummaryRow>
      </FactBox>
      <Passage label="요청 내용" text={content} />
      {changes.length === 0 ? (
        <p className="text-body-medium text-text-secondary">요청한 뒤에 이 곳을 바꾼 기록이 없습니다.</p>
      ) : (
        changes.map((change) => (
          <section
            key={`${change.sessionDate}-${change.sessionStartTime}`}
            className="flex flex-col gap-sm border-t border-border-subtle pt-md"
          >
            {change.sessionDate && (
              <h3 className="text-label-medium text-text-primary">
                {formatSession({ date: change.sessionDate, startTime: change.sessionStartTime })}
              </h3>
            )}
            {target === "POSTER" ? (
              <div className="grid grid-cols-2 gap-md">
                <Poster label="수정 전" url={change.before} />
                <Poster label="수정 후" url={change.after} />
              </div>
            ) : (
              <>
                <Passage label="수정 전" text={change.before} />
                <Passage label="수정 후" text={change.after} />
              </>
            )}
          </section>
        ))
      )}
    </Card>
  );
}

function Passage({ label, text }: { label: string; text?: string | null }) {
  return (
    <div className="flex flex-col gap-2xs">
      <p className="text-caption text-text-secondary">{label}</p>
      <p className="text-body-medium break-words whitespace-pre-wrap text-text-primary">{text || "(비어 있음)"}</p>
    </div>
  );
}

function Poster({ label, url }: { label: string; url?: string | null }) {
  return (
    <figure className="flex flex-col gap-2xs">
      <figcaption className="text-caption text-text-secondary">{label}</figcaption>
      {/* 서버가 준 주소라 next/image로 줄일 수 없다 */}
      {/* eslint-disable-next-line @next/next/no-img-element */}
      {url ? <img src={url} alt={`${label} 포스터`} className="w-full rounded-md" /> : <p className="text-body-medium">(없음)</p>}
    </figure>
  );
}

function Side({ correction: { correctionId, status, pageTakenDown } }: { correction: EventCorrection }) {
  if (status === "CONFIRMED") {
    return <Outcome done title="확인을 마친 요청입니다" />;
  }
  if (status === "REQUESTED_AGAIN") {
    return <Outcome done={false} title="다시 요청해 끝난 요청입니다" />;
  }
  return <Decision correctionId={correctionId} pageTakenDown={pageTakenDown} />;
}

function Decision({ correctionId, pageTakenDown }: { correctionId: number; pageTakenDown: boolean }) {
  const finish = useFinishTask(eventCorrectionKey(correctionId));
  const [confirmed, setConfirmed] = useState(false);
  const [content, setContent] = useState("");
  const confirm = useSubmit(async () => {
    await confirmCorrection(correctionId);
    await finish("수정을 확인했습니다");
  });
  const again = useSubmit(async () => {
    await requestCorrectionAgain(correctionId, content.trim());
    await finish("주최자에게 다시 요청했습니다");
  });

  return (
    <Card title="확인">
      {pageTakenDown && (
        <p className="text-body-small text-text-secondary">페이지를 내린 행사입니다. 확인한 뒤 행사 목록에서 다시 올릴 수 있습니다.</p>
      )}
      <CheckboxField label="요청한 내용이 고쳐졌습니다" checked={confirmed} onChange={(event) => setConfirmed(event.target.checked)} />
      <TextArea
        label="다시 요청할 내용"
        helper="덜 고쳐졌을 때만 적습니다. 기한은 오늘부터 3일입니다"
        value={content}
        onChange={(event) => setContent(event.target.value)}
        error={again.fieldErrors.content}
      />
      <FormError error={confirm.formError ?? again.formError} />
      <div className="flex justify-end gap-xs">
        <Button
          variant="secondary"
          size="medium"
          pending={again.pending}
          disabled={content.trim() === "" || confirm.pending}
          onClick={() => again.submit()}
        >
          다시 요청
        </Button>
        <Button size="medium" pending={confirm.pending} disabled={!confirmed || again.pending} onClick={() => confirm.submit()}>
          확인 완료
        </Button>
      </div>
    </Card>
  );
}
