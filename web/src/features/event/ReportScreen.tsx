"use client";

import { CircleCheck } from "lucide-react";
import { useState } from "react";
import { eventPageHref } from "@/shared/event/eventPages";
import { REPORT_REASONS, type ReportReason } from "@/shared/event/reportReasons";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { TextArea } from "@/shared/ui/TextArea";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { reportEvent } from "./eventApi";

type ReportScreenProps = { publicAddress: string; eventTitle: string };

/** 행사 신고 — 관리자가 확인하고 결과를 이메일로 한 줄 알린다 (docs/01 "신고") */
export function ReportScreen({ publicAddress, eventTitle }: ReportScreenProps) {
  const [reason, setReason] = useState<ReportReason>();
  const [content, setContent] = useState("");
  const [received, setReceived] = useState(false);
  const { submit, pending, fieldErrors, formError } = useSubmit(async (chosen: ReportReason) => {
    await reportEvent(publicAddress, { reason: chosen, content: content.trim() || null });
    setReceived(true);
  });

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar title="신고하기" backHref={eventPageHref(publicAddress)} />
      {received ? (
        <div role="status" className="my-auto">
          <EmptyState
            icon={CircleCheck}
            title="신고를 접수했습니다"
            description="관리자가 확인한 뒤 결과를 이메일로 한 줄 알려 드립니다."
            action={
              <ButtonLink href={eventPageHref(publicAddress)} variant="secondary" size="medium">
                행사로 돌아가기
              </ButtonLink>
            }
          />
        </div>
      ) : (
        <form
          className="flex flex-1 flex-col"
          onSubmit={(event) => {
            event.preventDefault();
            if (reason) {
              void submit(reason);
            }
          }}
        >
          <div className="flex flex-1 flex-col gap-xl px-lg pt-md pb-xl">
            <p className="text-body-small text-text-secondary">{eventTitle}</p>
            <RadioGroup label="무엇이 문제인가요?" error={fieldErrors.reason} stacked>
              {(Object.keys(REPORT_REASONS) as ReportReason[]).map((key) => (
                <RadioField key={key} name="reason" label={REPORT_REASONS[key]} checked={reason === key} onChange={() => setReason(key)} />
              ))}
            </RadioGroup>
            <TextArea
              label="내용"
              helper="처리 결과는 이메일로 한 줄 알려 드립니다"
              value={content}
              onChange={(event) => setContent(event.target.value)}
              error={fieldErrors.content}
            />
          </div>
          <div className="sticky bottom-0 flex flex-col gap-xs border-t border-border-subtle bg-bg-surface px-lg pt-sm pb-xl">
            <p className="text-caption text-text-secondary">주최자에게는 접수 사실을 알리지 않습니다.</p>
            <FormError error={formError} />
            <Button type="submit" fullWidth disabled={!reason} pending={pending}>
              신고하기
            </Button>
          </div>
        </form>
      )}
    </main>
  );
}
