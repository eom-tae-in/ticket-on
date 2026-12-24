"use client";

import { EllipsisVertical, Plus } from "lucide-react";
import { useState } from "react";
import { textOf } from "@/shared/lib/fieldValues";
import { formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { useAction } from "@/shared/lib/useAction";
import { Button } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { Menu, type MenuItem } from "@/shared/ui/Menu";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { TextField } from "@/shared/ui/TextField";
import {
  addAllDayDate,
  changePerformers,
  chooseSessionMode,
  followDefaultOperatingHours,
  overrideOperatingHours,
  removeDate,
  type EventSchedule,
  type OperatingHours,
  type ScheduleDate,
} from "./eventSetupApi";
import { FormDialog } from "@/shared/ui/FormDialog";
import { ManyDaysDialog } from "./ManyDaysDialog";
import { StepSection } from "./SetupFrame";
import { TIME_CHANGE_NOTICE, type ScheduleProps } from "./TimedSchedule";

const COLUMNS: readonly Column[] = [
  { label: "날짜", width: "w-[140px]" },
  { label: "운영 시간", width: "w-[220px]" },
  { label: "출연 (선택)" },
  { label: "메뉴", hidden: true, width: "w-[64px]" },
];

type DialogKind = { kind: "default-hours" } | { kind: "add" } | { kind: "hours" | "performers"; day: ScheduleDate };

/** 종일형 — 하루에 회차 하나. 운영 시간은 모든 날이 같고, 다른 날만 따로 정한다 */
export function AllDaySchedule({ path, schedule, phase, onChange }: ScheduleProps) {
  const [dialog, setDialog] = useState<DialogKind>();
  const timesLocked = phase === "closed";
  const close = () => setDialog(undefined);
  const change = useAction(async (action: () => Promise<unknown>) => {
    await action();
    await onChange();
  });

  function menuOf(day: ScheduleDate): MenuItem[] {
    const datePath = { ...path, date: day.date };
    return [
      ...(timesLocked ? [] : [{ label: "운영 시간 따로 정하기", onSelect: () => setDialog({ kind: "hours" as const, day }) }]),
      ...(!timesLocked && day.operatingHoursOverride
        ? [{ label: "기본 운영 시간으로", onSelect: () => void change.run(() => followDefaultOperatingHours(datePath)) }]
        : []),
      { label: "출연 적기", onSelect: () => setDialog({ kind: "performers", day }) },
      { label: "지우기", onSelect: () => void change.run(() => removeDate(datePath)) },
    ];
  }

  return (
    <>
      <StepSection
        title="기본 운영 시간"
        description={["따로 정하지 않은 날은 모두 이 시간입니다.", phase === "open" && TIME_CHANGE_NOTICE].filter(Boolean).join(" ")}
        action={
          !timesLocked && (
            <Button variant="secondary" size="medium" onClick={() => setDialog({ kind: "default-hours" })}>
              바꾸기
            </Button>
          )
        }
      >
        <p className="text-body-medium text-text-primary">{hoursText(schedule.defaultOperatingHours)}</p>
      </StepSection>
      <StepSection title="날짜 목록" description="날짜마다 회차가 하나씩 생깁니다.">
        {schedule.dates.length > 0 && (
          <Table label="날짜 목록" columns={COLUMNS}>
            {schedule.dates.map((day) => {
              const name = formatMonthDayWeekday(day.date);
              return (
                <TableRow key={day.date}>
                  <TableCell primary>{name}</TableCell>
                  <TableCell>{day.operatingHoursOverride ? hoursText(day.operatingHoursOverride) : "기본 운영 시간"}</TableCell>
                  <TableCell>{day.sessions[0]?.performers ?? "–"}</TableCell>
                  <TableCell align="end">
                    <Menu
                      label={`${name} 메뉴`}
                      align="end"
                      items={menuOf(day)}
                      trigger={(button) => (
                        <IconButton
                          {...button}
                          size="small"
                          label={`${name} 메뉴`}
                          icon={<EllipsisVertical aria-hidden className="size-icon-md" />}
                        />
                      )}
                    />
                  </TableCell>
                </TableRow>
              );
            })}
          </Table>
        )}
        <div>
          <Button
            variant="secondary"
            size="medium"
            leadingIcon={<Plus aria-hidden className="size-icon-md" />}
            onClick={() => setDialog({ kind: "add" })}
          >
            날짜 추가
          </Button>
        </div>
      </StepSection>
      {dialog?.kind === "add" && (
        <ManyDaysDialog
          title="날짜 추가"
          summaryOf={(count) => `${count}일을 추가합니다.`}
          addDay={(date) => addAllDayDate(path, date)}
          onAdded={onChange}
          onClose={close}
        />
      )}
      {dialog?.kind === "default-hours" && (
        <HoursDialog
          title="기본 운영 시간"
          hours={schedule.defaultOperatingHours}
          fieldPrefix="defaultOperatingHours."
          onSave={(defaultOperatingHours) => chooseSessionMode(path, { sessionMode: "ALL_DAY", defaultOperatingHours }).then(onChange)}
          onClose={close}
        />
      )}
      {dialog?.kind === "hours" && (
        <HoursDialog
          title={`${formatMonthDayWeekday(dialog.day.date)} 운영 시간`}
          hours={dialog.day.operatingHours}
          onSave={(hours) => overrideOperatingHours({ ...path, date: dialog.day.date }, hours).then(onChange)}
          onClose={close}
        />
      )}
      {dialog?.kind === "performers" && (
        <FormDialog
          title={`${formatMonthDayWeekday(dialog.day.date)} 출연`}
          submitLabel="저장하기"
          onSubmit={async (values) => {
            await changePerformers({ ...path, sessionId: dialog.day.sessions[0].sessionId }, textOf(values, "performers").trim() || null);
            await onChange();
          }}
          onClose={close}
        >
          {(fieldErrors) => (
            <TextField
              size="medium"
              label="출연 (선택)"
              name="performers"
              maxLength={100}
              placeholder="김배우 · 박배우"
              defaultValue={dialog.day.sessions[0]?.performers ?? ""}
              error={fieldErrors.performers}
            />
          )}
        </FormDialog>
      )}
    </>
  );
}

type HoursDialogProps = {
  title: string;
  hours: EventSchedule["defaultOperatingHours"];
  /** 서버가 칸 오류에 붙이는 앞 이름 */
  fieldPrefix?: string;
  onSave: (hours: OperatingHours) => Promise<unknown>;
  onClose: () => void;
};

function HoursDialog({ title, hours, fieldPrefix = "", onSave, onClose }: HoursDialogProps) {
  return (
    <FormDialog
      title={title}
      submitLabel="저장하기"
      onSubmit={async (values) => {
        await onSave({
          openTime: textOf(values, "openTime"),
          closeTime: textOf(values, "closeTime"),
          lastEntryTime: textOf(values, "lastEntryTime") || null,
        });
      }}
      onClose={onClose}
    >
      {(fieldErrors) => {
        const field = (name: keyof OperatingHours) => ({
          type: "time",
          name,
          defaultValue: hours?.[name] ?? "",
          error: fieldErrors[`${fieldPrefix}${name}`],
        });
        return (
          <>
            <div className="grid items-start gap-md md:grid-cols-2">
              <TextField size="medium" label="여는 시각" {...field("openTime")} />
              <TextField size="medium" label="닫는 시각" {...field("closeTime")} />
            </div>
            <TextField
              size="medium"
              label="마지막 입장 (선택)"
              helper="비우면 닫는 시각까지 들어올 수 있습니다"
              {...field("lastEntryTime")}
            />
          </>
        );
      }}
    </FormDialog>
  );
}

export function hoursText(hours: EventSchedule["defaultOperatingHours"]): string {
  if (!hours) {
    return "–";
  }
  return `${hours.openTime} – ${hours.closeTime}${hours.lastEntryTime ? ` · 마지막 입장 ${hours.lastEntryTime}` : ""}`;
}
