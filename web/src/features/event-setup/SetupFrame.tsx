"use client";

import { Check, ChevronRight, LoaderCircle } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState, type ReactNode } from "react";
import { formatRecentTime } from "@/shared/lib/koreanTime";
import { classNames } from "@/shared/lib/classNames";
import { eventSettingsPage, eventsPage } from "@/shared/navigation/organizerPages";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { WizardSteps } from "@/shared/ui/WizardSteps";
import { editPhaseOf } from "./editPhase";
import type { EventWizard } from "./eventSetupApi";
import { SETUP_STEPS, setupPage, stepIndexOf, type SetupStep } from "./setupSteps";

/** 행사 만들기가 아닌 다른 일을 하다가 이 화면만 열었다 */
export type Detour = {
  /** 행사 이름 위의 작은 글 */
  caption: string;
  backLabel: string;
  /** 마치면 돌아갈 화면 */
  page: string;
};

type SetupFrameProps = {
  organizerId: number;
  /** 아직 만들지 않은 행사면 없다 */
  wizard?: EventWizard;
  step: SetupStep;
  /** 옮기기 전에 남은 것을 저장하고 행사 번호를 돌려준다. 저장하지 못했으면 옮기지 않는다. 바로바로 저장하는 단계는 넣지 않는다 */
  onLeave?: () => Promise<number | undefined>;
  saving?: boolean;
  /** 아직 아무것도 적지 않았다 — 묻지 않고 나간다 */
  nothingToSave?: boolean;
  /** 아래 왼쪽의 작은 안내 */
  footnote?: string;
  /** [다음] 대신 두는 마지막 단계의 버튼 */
  finish?: ReactNode;
  /** 내용의 폭. 좌석 배치도는 화면을 가득 쓴다 */
  width?: "narrow" | "wide" | "full";
  /** 있으면 단계를 보이지 않고, 마치면 그 화면으로 돌아간다 */
  detour?: Detour;
  children: ReactNode;
};

const WIDTHS = {
  narrow: "mx-auto w-full max-w-[640px] px-md pt-md pb-4xl",
  wide: "mx-auto w-full max-w-[792px] px-md pt-md pb-4xl",
  full: "flex min-h-0 flex-1 flex-col",
};

/** 예매가 열린 뒤 그 화면에서 지켜야 하는 것. 어긋나면 서버가 거절하고 까닭을 알려 준다 */
const RULES_AFTER_OPENING: Partial<Record<SetupStep, string>> = {
  SCHEDULE: "회차는 더할 수 있고, 티켓이 있는 회차는 지울 수 없습니다. 회차의 날짜와 시간은 시작 1주일 전까지 바꿀 수 있고, 이미 산 분에게 알립니다.",
  SEATING:
    "티켓이 걸린 좌석은 옮기거나 지울 수 없고, 티켓이 있는 구역도 지울 수 없습니다. 정원은 늘리기만 합니다. 빈 블록은 더할 수 있습니다.",
  PRICING: "바꾼 가격과 할인은 새 예매부터 적용됩니다. 이미 산 표는 그대로입니다.",
};

/**
 * 행사 만들기 화면의 틀 — 위에 저장 상태와 단계, 아래에 이전과 다음.
 * 판매를 시작한 행사는 단계를 차례로 밟지 않고 한 화면만 고친 뒤 설정으로 돌아간다.
 */
export function SetupFrame({ organizerId, wizard, step, onLeave, saving = false, nothingToSave = false, footnote, finish, width = "wide", detour, children }: SetupFrameProps) {
  const router = useRouter();
  const [moving, setMoving] = useState(false);
  const [askingToDiscard, setAskingToDiscard] = useState(false);
  const index = stepIndexOf(step);
  const previous = SETUP_STEPS[index - 1];
  const next = SETUP_STEPS[index + 1];
  const phase = wizard ? editPhaseOf(wizard) : "draft";
  const isDraft = phase === "draft" && !detour;
  const exitPage = detour?.page ?? (wizard && !isDraft ? eventSettingsPage(organizerId, wizard.eventId) : eventsPage(organizerId));
  const rule = phase === "open" ? RULES_AFTER_OPENING[step] : undefined;

  /** 옮길 수 있으면 행사 번호를, 저장하지 못했으면 undefined를 준다 */
  async function saveBeforeLeaving(): Promise<number | undefined> {
    setMoving(true);
    try {
      return onLeave ? await onLeave() : wizard?.eventId;
    } finally {
      setMoving(false);
    }
  }

  async function moveTo(target: SetupStep) {
    const eventId = await saveBeforeLeaving();
    if (eventId === undefined) {
      return;
    }
    const page = setupPage(organizerId, eventId, target);
    // 새 행사를 만들었으면 뒤로 가기로 빈 첫 단계에 돌아가 하나 더 만들지 않게 주소를 갈아 끼운다
    if (wizard) {
      router.push(page);
    } else {
      router.replace(page);
    }
  }

  async function exit() {
    if (!nothingToSave && (await saveBeforeLeaving()) === undefined) {
      setAskingToDiscard(true);
    } else {
      router.push(exitPage);
    }
  }

  return (
    <div className="flex min-h-dvh flex-col bg-bg-surface">
      <header className="flex min-h-[68px] items-center justify-between gap-md border-b border-border-default px-md py-xs md:px-2xl">
        <div className="min-w-0">
          <p className="text-caption text-text-secondary">{detour?.caption ?? (isDraft ? "행사 만들기" : `행사 설정 · ${SETUP_STEPS[index].label}`)}</p>
          <h1 className="truncate text-heading-small text-text-primary">{wizard?.basicInformation.title ?? "새 행사"}</h1>
        </div>
        <div className="flex shrink-0 items-center gap-md">
          <SaveState wizard={wizard} saving={saving} />
          {isDraft && (
            <Button variant="tertiary" size="medium" pending={moving} onClick={exit}>
              나가기
            </Button>
          )}
        </div>
      </header>
      {isDraft && (
        <WizardSteps
          label="행사 만들기 단계"
          steps={SETUP_STEPS.map((candidate, candidateIndex) => ({
            label: candidate.label,
            state: candidateIndex === index ? "current" : isDone(candidateIndex, index, wizard) ? "done" : "upcoming",
            onSelect: wizard && candidateIndex !== index ? () => moveTo(candidate.step) : undefined,
          }))}
        />
      )}
      {rule && (
        <div className={classNames("px-md pt-md md:px-2xl", width === "full" && "pb-md")}>
          <Banner title="판매 중인 행사입니다">{rule}</Banner>
        </div>
      )}
      <main className={classNames("flex-1", WIDTHS[width])}>{children}</main>
      <section aria-label="단계 이동" className="sticky bottom-0 z-10 flex min-h-[76px] flex-wrap items-center justify-between gap-md border-t border-border-default bg-bg-surface px-md py-sm md:px-2xl">
        <p className="text-caption text-text-secondary">{isDraft ? footnote : "바꾼 것은 바로 저장됩니다"}</p>
        <div className="ms-auto flex gap-xs">
          {!isDraft && (
            <Button size="medium" pending={moving} onClick={exit}>
              {detour?.backLabel ?? "설정으로 돌아가기"}
            </Button>
          )}
          {isDraft && previous && (
            <Button variant="secondary" size="medium" disabled={moving} onClick={() => moveTo(previous.step)}>
              이전: {previous.label}
            </Button>
          )}
          {isDraft && next && (
            <Button
              size="medium"
              pending={moving}
              onClick={() => moveTo(next.step)}
              trailingIcon={<ChevronRight aria-hidden className="size-icon-md" />}
            >
              다음: {next.label}
            </Button>
          )}
          {isDraft && finish}
        </div>
      </section>
      <Dialog
        open={askingToDiscard}
        title="저장하지 못했습니다"
        onClose={() => setAskingToDiscard(false)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => router.push(exitPage)}>
              저장하지 않고 나가기
            </Button>
            <Button size="medium" onClick={() => setAskingToDiscard(false)}>
              이어서 고치기
            </Button>
          </>
        }
      >
        지금 나가면 마지막으로 저장한 뒤에 적은 것이 사라집니다.
      </Dialog>
    </div>
  );
}

function isDone(candidateIndex: number, currentIndex: number, wizard: EventWizard | undefined): boolean {
  return candidateIndex < currentIndex || (!!wizard && candidateIndex < wizard.wizardProgress.stepNumber);
}

function SaveState({ wizard, saving }: { wizard?: EventWizard; saving: boolean }) {
  return (
    <p role="status" className="flex items-center gap-2xs text-caption text-text-secondary">
      {saving ? (
        <>
          <LoaderCircle aria-hidden className="size-icon-sm animate-spin motion-reduce:animate-none" />
          저장하는 중
        </>
      ) : (
        wizard && (
          <>
            <Check aria-hidden className="size-icon-sm text-icon-success" />
            자동 저장됨 · {formatRecentTime(wizard.lastModifiedAt)}
          </>
        )
      )}
    </p>
  );
}

/** 단계의 제목 */
export function StepTitle({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-2xs">
      <h2 className="text-heading-xl text-text-primary">{title}</h2>
      <p className="text-body-medium text-text-secondary">{children}</p>
    </div>
  );
}

/** 아직 넣을 수 없는 까닭이나 비어 있음을 알리는 한 줄 */
export function SectionNote({ children }: { children: ReactNode }) {
  return <p className="rounded-lg border border-border-default bg-bg-subtle p-md text-body-small text-text-secondary">{children}</p>;
}

/** 단계 안의 한 묶음 */
export function StepSection({ title, description, action, children }: { title: string; description?: string; action?: ReactNode; children: ReactNode }) {
  return (
    <section aria-label={title} className="flex flex-col gap-md">
      <div className="flex items-end justify-between gap-md">
        <div className="flex flex-col gap-3xs">
          <h2 className="text-heading-small text-text-primary">{title}</h2>
          {description && <p className="text-body-small text-text-secondary">{description}</p>}
        </div>
        {action}
      </div>
      {children}
    </section>
  );
}
