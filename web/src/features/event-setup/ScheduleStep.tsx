"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useId, useState } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { classNames } from "@/shared/lib/classNames";
import { useAction } from "@/shared/lib/useAction";
import { AllDaySchedule } from "./AllDaySchedule";
import { editPhaseOf } from "./editPhase";
import type { StepProps } from "./EventSetup";
import { chooseSessionMode, eventKey, eventPartKey, getSchedule, type EventSchedule } from "./eventSetupApi";
import { SetupFrame, StepSection, StepTitle } from "./SetupFrame";
import { TimedSchedule } from "./TimedSchedule";

type SessionMode = NonNullable<EventSchedule["sessionMode"]>;

const MODES: { mode: SessionMode; label: string; description: string }[] = [
  { mode: "TIMED", label: "회차형", description: "시작 시각이 있는 회차를 여러 개 — 공연, 시간대를 나눈 전시" },
  { mode: "ALL_DAY", label: "종일형", description: "하루에 회차 하나, 운영 시간 안에 아무 때나 입장 — 전시, 페스티벌" },
];
/** 종일형을 고르면 먼저 넣어 두는 운영 시간. 서버가 함께 받아야 저장한다 */
const FIRST_OPERATING_HOURS = { openTime: "10:00", closeTime: "18:00" };

/** 2단계 회차 */
export function ScheduleStep({ path, wizard }: StepProps) {
  const queryClient = useQueryClient();
  const schedule = useQuery({ queryKey: eventPartKey(path, "schedule"), queryFn: () => getSchedule(path) });
  const phase = editPhaseOf(wizard);
  const reload = () => queryClient.invalidateQueries({ queryKey: eventKey(path) });

  const choose = useAction(async (sessionMode: SessionMode) => {
    await chooseSessionMode(path, {
      sessionMode,
      defaultOperatingHours: sessionMode === "ALL_DAY" ? FIRST_OPERATING_HOURS : undefined,
    });
    await reload();
  });

  return (
    <SetupFrame
      organizerId={path.organizerId}
      wizard={wizard}
      step="SCHEDULE"
      saving={choose.pending}
      footnote="바꾼 것은 바로 저장됩니다"
    >
      <div className="flex flex-col gap-3xl">
        <StepTitle title="회차">관객이 고를 날짜와 시간입니다. 좌석 재고는 회차마다 따로 셉니다.</StepTitle>
        <QueryView query={schedule}>
          {(data) => (
            <>
              <StepSection
                title="회차 방식"
                description={data.dates.length > 0 ? "바꾸려면 아래 날짜를 모두 지워 주세요." : undefined}
              >
                <div role="radiogroup" aria-label="회차 방식" className="grid gap-md md:grid-cols-2">
                  {MODES.map(({ mode, label, description }) => (
                    <ModeCard
                      key={mode}
                      label={label}
                      description={description}
                      checked={data.sessionMode === mode}
                      disabled={choose.pending || phase === "closed" || (data.dates.length > 0 && data.sessionMode !== mode)}
                      onSelect={() => choose.run(mode)}
                    />
                  ))}
                </div>
              </StepSection>
              {data.sessionMode === "TIMED" && <TimedSchedule path={path} schedule={data} phase={phase} onChange={reload} />}
              {data.sessionMode === "ALL_DAY" && <AllDaySchedule path={path} schedule={data} phase={phase} onChange={reload} />}
            </>
          )}
        </QueryView>
      </div>
    </SetupFrame>
  );
}

type ModeCardProps = { label: string; description: string; checked: boolean; disabled: boolean; onSelect: () => void };

function ModeCard({ label, description, checked, disabled, onSelect }: ModeCardProps) {
  const id = useId();
  const [focused, setFocused] = useState(false);

  return (
    <label
      htmlFor={id}
      className={classNames(
        "flex flex-col gap-2xs rounded-lg border p-md",
        checked ? "border-border-brand bg-bg-brand-subtle" : "border-border-default bg-bg-surface",
        disabled ? "cursor-not-allowed" : "cursor-pointer",
        !disabled && !checked && "hover:bg-bg-subtle",
        focused && "outline-2 outline-border-focus",
      )}
    >
      <input
        id={id}
        type="radio"
        name="sessionMode"
        aria-label={label}
        aria-describedby={`${id}-description`}
        checked={checked}
        disabled={disabled}
        onChange={onSelect}
        onFocus={(event) => setFocused(event.target.matches(":focus-visible"))}
        onBlur={() => setFocused(false)}
        className="sr-only"
      />
      <span className={classNames("text-label-large", disabled && !checked ? "text-text-disabled" : "text-text-primary")}>{label}</span>
      <span id={`${id}-description`} className={classNames("text-body-small", disabled && !checked ? "text-text-disabled" : "text-text-secondary")}>
        {description}
      </span>
    </label>
  );
}
