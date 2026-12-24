"use client";

import { useState } from "react";
import { CONTENT_TARGETS, type ContentTarget } from "@/shared/event/contentTargets";
import { Card } from "@/shared/layout/Card";
import { addDays, koreanToday } from "@/shared/lib/koreanTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { organizerDossierPage } from "@/shared/navigation/adminPages";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { ConfirmedButton } from "@/shared/ui/ConfirmedButton";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { Select } from "@/shared/ui/Select";
import { TextArea } from "@/shared/ui/TextArea";
import { TextField } from "@/shared/ui/TextField";
import { closeEventReports, eventReportsKey, requestCorrection, takeDownPage, type EventReports } from "./adminReviewApi";
import { DelayOnBehalf, PerformerChangeOnBehalf } from "./ChangeOnBehalf";
import { useFinishTask } from "./useFinishTask";

type Action = "correction" | "takedown" | "performer" | "delay" | "suspension" | "elsewhere" | "none";

const ACTIONS: Record<Action, { label: string; description?: string }> = {
  correction: { label: "수정 요청", description: "주최자가 고치고 관리자가 확인" },
  takedown: { label: "페이지 내리기", description: "산 표는 그대로 유효, 환불 없음" },
  performer: { label: "출연자 변경 대신 처리", description: "주최자가 알리지 않은 변경" },
  delay: { label: "공연 지연 대신 처리", description: "들어온 분에게 10% 환급" },
  suspension: { label: "정지 단계로", description: "사기·허위가 의심될 때" },
  elsewhere: { label: "조치하고 닫기", description: "여기 밖에서 이미 조치했을 때" },
  none: { label: "문제 없음", description: "신고한 분에게 문제를 찾지 못했다고 알림" },
};

/** 신고의 조치 — 문제의 종류에 따라 하나를 고른다 (docs/01 "관리자가 쓰는 조치는 문제의 종류로 갈립니다") */
export function ReportActions({ review }: { review: EventReports }) {
  const [action, setAction] = useState<Action>();
  const sessions = review.sessions.filter((session) => !session.cancelled);
  const possible: Record<Action, boolean> = {
    // 판매가 끝나면 주최자가 고칠 수 없다
    correction: review.correctable,
    takedown: !review.pageTakenDown,
    performer: sessions.some((session) => !session.started),
    delay: sessions.some((session) => session.started),
    suspension: true,
    elsewhere: true,
    none: true,
  };
  const askOwner =
    review.ownerEmail && `mailto:${review.ownerEmail}?subject=${encodeURIComponent(`[ticket-on] ${review.eventTitle} 확인 요청`)}`;

  return (
    <Card title="조치">
      <RadioGroup label="무엇을 할까요?" stacked>
        {(Object.keys(ACTIONS) as Action[])
          .filter((key) => possible[key])
          .map((key) => (
            <RadioField
              key={key}
              name="action"
              label={ACTIONS[key].label}
              description={ACTIONS[key].description}
              checked={action === key}
              onChange={() => setAction(key)}
            />
          ))}
      </RadioGroup>
      {action === "correction" && <CorrectionForm eventId={review.eventId} />}
      {action === "takedown" && <TakedownForm eventId={review.eventId} />}
      {action === "performer" && (
        <PerformerChangeOnBehalf eventId={review.eventId} sessions={sessions.filter((session) => !session.started)} />
      )}
      {action === "delay" && <DelayOnBehalf eventId={review.eventId} sessions={sessions.filter((session) => session.started)} />}
      {action === "suspension" && (
        <div className="flex justify-end">
          <ButtonLink href={organizerDossierPage(review.organizerId)} size="medium">
            주최자 상세에서 정지
          </ButtonLink>
        </div>
      )}
      {action === "elsewhere" && <Closing eventId={review.eventId} result="ACTION_TAKEN" label="조치함으로 닫기" />}
      {action === "none" && <Closing eventId={review.eventId} result="NO_PROBLEM_FOUND" label="문제 없음으로 닫기" />}
      {askOwner && (
        <a
          href={askOwner}
          className="inline-flex min-h-control-md items-center justify-center rounded-md text-label-medium text-text-brand hover:bg-bg-neutral"
        >
          주최자에게 확인 요청
        </a>
      )}
      <p className="text-caption text-text-secondary">
        신고한 분에게는 결과 한 줄만 이메일로 가고, 주최자에게는 신고가 있었다고 알리지 않습니다.
      </p>
    </Card>
  );
}

function CorrectionForm({ eventId }: { eventId: number }) {
  const finish = useFinishTask(eventReportsKey(eventId));
  const today = koreanToday();
  const [target, setTarget] = useState<ContentTarget | "">("");
  const [content, setContent] = useState("");
  const [dueDate, setDueDate] = useState(addDays(today, 3));
  const { submit, pending, fieldErrors, formError } = useSubmit(
    async (chosen: ContentTarget) => {
      await requestCorrection(eventId, { target: chosen, content: content.trim(), dueDate: dueDate || undefined });
      await finish("주최자에게 수정을 요청했습니다");
    },
    { fieldOfCode: { CORRECTION_DUE_DATE_IN_PAST: "dueDate" } },
  );

  return (
    <>
      <Select
        size="medium"
        label="고칠 곳"
        placeholder="고칠 곳 고르기"
        options={Object.entries(CONTENT_TARGETS).map(([value, label]) => ({ value, label }))}
        value={target}
        onChange={(event) => setTarget(event.target.value as ContentTarget | "")}
        error={fieldErrors.target}
      />
      <TextArea
        label="요청 내용"
        helper="주최자에게 그대로 보냅니다"
        value={content}
        onChange={(event) => setContent(event.target.value)}
        error={fieldErrors.content}
      />
      <TextField
        size="medium"
        type="date"
        label="기한"
        helper="넘기면 페이지를 내릴 수 있습니다"
        min={today}
        value={dueDate}
        onChange={(event) => setDueDate(event.target.value)}
        error={fieldErrors.dueDate}
      />
      <FormError error={formError} />
      <Button size="medium" pending={pending} disabled={target === "" || content.trim() === ""} onClick={() => target && submit(target)}>
        수정 요청 보내기
      </Button>
    </>
  );
}

function TakedownForm({ eventId }: { eventId: number }) {
  const finish = useFinishTask(eventReportsKey(eventId));
  const [reason, setReason] = useState("");
  const { submit, pending, fieldErrors, formError } = useSubmit(async () => {
    await takeDownPage(eventId, reason.trim());
    await finish("행사 페이지를 내렸습니다");
  });

  return (
    <>
      <TextArea
        label="사유"
        helper="운영진에게 그대로 보냅니다"
        value={reason}
        onChange={(event) => setReason(event.target.value)}
        error={fieldErrors.reason}
      />
      <FormError error={formError} />
      <ConfirmedButton
        label="페이지 내리기"
        title="행사 페이지를 내릴까요?"
        pending={pending}
        disabled={reason.trim() === ""}
        onConfirm={() => submit()}
      >
        판매도 함께 멈춥니다. 이미 산 표는 그대로 쓸 수 있고, 남은 공연이 있으면 산 분에게 알립니다. 나중에 다시 올릴 수 있습니다.
      </ConfirmedButton>
    </>
  );
}

function Closing({ eventId, result, label }: { eventId: number; result: "ACTION_TAKEN" | "NO_PROBLEM_FOUND"; label: string }) {
  const finish = useFinishTask(eventReportsKey(eventId));
  const { submit, pending, formError } = useSubmit(async () => {
    await closeEventReports(eventId, result);
    await finish("신고를 닫았습니다");
  });
  return (
    <>
      <FormError error={formError} />
      <Button size="medium" pending={pending} onClick={() => submit()}>
        {label}
      </Button>
    </>
  );
}
