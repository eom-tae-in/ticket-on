import type { ReactNode } from "react";
import { Breadcrumb } from "@/shared/layout/Breadcrumb";
import { formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { Banner } from "@/shared/ui/Banner";
import { PageHeader } from "@/shared/ui/PageHeader";
import { WORK_QUEUE } from "./workKinds";

type TaskFrameProps = { name: string; title?: string; description: ReactNode; children: ReactNode };

/** 한 칸짜리 처리 화면의 틀 */
export function TaskFrame({ name, title = name, description, children }: TaskFrameProps) {
  return (
    <>
      <PageHeader breadcrumb={<Breadcrumb parent={WORK_QUEUE} current={name} />} title={title} description={description} />
      <div className="flex max-w-[640px] flex-col gap-md">{children}</div>
    </>
  );
}

type OutcomeProps = { done: boolean; title: string; at?: string | null; reason?: string | null };

/** 이미 처리한 건 — 언제 어떻게 처리했는지 */
export function Outcome({ done, title, at, reason }: OutcomeProps) {
  return (
    <Banner tone={done ? "success" : "neutral"} title={title}>
      {at && <p>{formatMoment(at)} 처리</p>}
      {reason && <p>사유: {reason}</p>}
    </Banner>
  );
}

/** 3/11 (수) 16:40 */
export function formatMoment(at: string): string {
  return `${formatMonthDayWeekday(at)} ${formatTime(at)}`;
}
