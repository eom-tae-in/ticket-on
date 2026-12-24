"use client";

import { EllipsisVertical, Plus } from "lucide-react";
import { useState } from "react";
import { textOf } from "@/shared/lib/fieldValues";
import { formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { useAction } from "@/shared/lib/useAction";
import { Button } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { Menu } from "@/shared/ui/Menu";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { TextField } from "@/shared/ui/TextField";
import type { EditPhase } from "./editPhase";
import {
  addTimedSession,
  changePerformers,
  changeSessionDateTime,
  removeSession,
  type EventPath,
  type EventSchedule,
  type ScheduleSession,
} from "./eventSetupApi";
import { FormDialog } from "@/shared/ui/FormDialog";
import { ManyDaysDialog } from "./ManyDaysDialog";
import { StepSection } from "./SetupFrame";

/** 예매가 끝난 회차의 날짜와 시간은 연기 신청으로만 옮긴다 */
const TIMES_LOCKED_REASON = "예매가 끝나 바꿀 수 없습니다. 예매 현황에서 연기를 신청해 주세요";

/** 이미 산 사람이 있는 회차의 시간을 바꾸면 따라오는 일 */
export const TIME_CHANGE_NOTICE = "바꾸면 이미 산 분에게 알리고, 그 표는 공제 없이 취소할 수 있습니다. 회차 시작 1주일 전부터는 연기를 신청해 주세요.";

export type ScheduleProps = { path: EventPath; schedule: EventSchedule; phase: EditPhase; onChange: () => Promise<unknown> };

type DatedSession = ScheduleSession & { date: string };

const COLUMNS: readonly Column[] = [
  { label: "날짜", width: "w-[140px]" },
  { label: "시작", width: "w-[90px]" },
  { label: "종료 (선택)", width: "w-[110px]" },
  { label: "출연 (선택)" },
  { label: "메뉴", hidden: true, width: "w-[64px]" },
];

/** 회차형 — 시작 시각이 있는 회차의 목록 */
export function TimedSchedule({ path, schedule, phase, onChange }: ScheduleProps) {
  const [dialog, setDialog] = useState<"add" | "add-many" | DatedSession>();
  const sessions = schedule.dates.flatMap(({ date, sessions: ofDate }) => ofDate.map((session) => ({ ...session, date })));
  const close = () => setDialog(undefined);

  const remove = useAction(async ({ sessionId }: DatedSession) => {
    await removeSession({ ...path, sessionId });
    await onChange();
  });

  return (
    <StepSection
      title="회차 목록"
      description="같은 날 두 회차도 됩니다. 종료 시각은 지금 비워도 되고, 회차 시작 1주일 전에 입력을 요청합니다."
    >
      {sessions.length > 0 && (
        <Table label="회차 목록" columns={COLUMNS}>
          {sessions.map((session) => {
            const name = `${formatMonthDayWeekday(session.date)} ${session.startTime}`;
            return (
              <TableRow key={session.sessionId}>
                <TableCell primary caption={session.cancelled && "취소됨"}>
                  {formatMonthDayWeekday(session.date)}
                </TableCell>
                <TableCell>{session.startTime}</TableCell>
                <TableCell>{session.endTime ?? "–"}</TableCell>
                <TableCell>{session.performers ?? "–"}</TableCell>
                <TableCell align="end">
                  {!session.cancelled && (
                    <Menu
                      label={`${name} 회차 메뉴`}
                      align="end"
                      items={[
                        { label: "고치기", onSelect: () => setDialog(session) },
                        ...(phase === "closed" ? [] : [{ label: "지우기", onSelect: () => remove.run(session) }]),
                      ]}
                      trigger={(button) => (
                        <IconButton
                          {...button}
                          size="small"
                          label={`${name} 회차 메뉴`}
                          icon={<EllipsisVertical aria-hidden className="size-icon-md" />}
                        />
                      )}
                    />
                  )}
                </TableCell>
              </TableRow>
            );
          })}
        </Table>
      )}
      {phase !== "closed" && (
        <div className="flex flex-wrap gap-xs">
          <Button variant="secondary" size="medium" leadingIcon={<Plus aria-hidden className="size-icon-md" />} onClick={() => setDialog("add")}>
            회차 추가
          </Button>
          <Button variant="tertiary" size="medium" onClick={() => setDialog("add-many")}>
            같은 시간으로 여러 날 추가
          </Button>
        </div>
      )}
      {dialog === "add-many" && (
        <ManyDaysDialog
          title="여러 날 추가"
          summaryOf={(count) => `회차 ${count}개를 추가합니다.`}
          addDay={(date, values) => addTimedSession(path, { date, ...timesOf(values) })}
          onAdded={onChange}
          onClose={close}
        >
          {(fieldErrors) => <TimeFields fieldErrors={fieldErrors} />}
        </ManyDaysDialog>
      )}
      {dialog && dialog !== "add-many" && (
        <SessionDialog
          path={path}
          session={dialog === "add" ? undefined : dialog}
          lastSession={sessions.at(-1)}
          phase={phase}
          onChange={onChange}
          onClose={close}
        />
      )}
    </StepSection>
  );
}

type SessionDialogProps = {
  path: EventPath;
  /** 고칠 회차. 새로 넣으면 없다 */
  session?: DatedSession;
  /** 새 회차의 시각을 미리 채울 때 본뜬다 */
  lastSession?: DatedSession;
  phase: EditPhase;
  onChange: () => Promise<unknown>;
  onClose: () => void;
};

function SessionDialog({ path, session, lastSession, phase, onChange, onClose }: SessionDialogProps) {
  const initial = session ?? lastSession;
  const timesLocked = !!session && phase === "closed";
  // 비어 있던 종료 시각은 판매가 끝난 뒤에도 적을 수 있다. 행사가 끝났는지를 그것으로 안다
  const endTimeLocked = timesLocked && !!session.endTime;

  async function save(values: FormData) {
    // 잠긴 칸은 폼에 실리지 않는다
    const entered = timesOf(values);
    const date = timesLocked ? session.date : textOf(values, "date");
    const times = {
      startTime: timesLocked ? (session.startTime ?? "") : entered.startTime,
      endTime: endTimeLocked ? (session.endTime ?? null) : entered.endTime,
    };
    const performers = phase === "closed" ? (session?.performers ?? null) : textOf(values, "performers").trim() || null;
    let sessionId = session?.sessionId;
    if (session) {
      if (date !== session.date || times.startTime !== session.startTime || times.endTime !== (session.endTime ?? null)) {
        await changeSessionDateTime({ ...path, sessionId: session.sessionId }, { date, ...times });
      }
    } else {
      const changed = await addTimedSession(path, { date, ...times });
      sessionId = changed.dates.find((candidate) => candidate.date === date)?.sessions.find(({ startTime }) => startTime === times.startTime)?.sessionId;
    }
    try {
      if (sessionId !== undefined && performers !== (session?.performers ?? null)) {
        await changePerformers({ ...path, sessionId }, performers);
      }
    } finally {
      await onChange();
    }
  }

  return (
    <FormDialog
      title={session ? "회차 고치기" : "회차 추가"}
      submitLabel={session ? "고치기" : "추가하기"}
      onSubmit={save}
      onClose={onClose}
      fieldOfCode={{ SESSION_START_TIME_TAKEN: "startTime" }}
    >
      {(fieldErrors) => (
        <>
          <TextField size="medium" type="date" label="날짜" name="date" defaultValue={initial?.date} disabled={timesLocked} error={fieldErrors.date} />
          <TimeFields
            fieldErrors={fieldErrors}
            startTime={initial?.startTime}
            endTime={initial?.endTime}
            startTimeLocked={timesLocked}
            endTimeLocked={endTimeLocked}
          />
          {session && phase === "open" && <p>{TIME_CHANGE_NOTICE}</p>}
          <TextField
            size="medium"
            label="출연 (선택)"
            name="performers"
            maxLength={100}
            placeholder="김배우 · 박배우"
            defaultValue={session?.performers ?? ""}
            disabled={phase === "closed"}
            error={fieldErrors.performers}
          />
        </>
      )}
    </FormDialog>
  );
}

type TimeFieldsProps = {
  fieldErrors: Readonly<Record<string, string>>;
  startTime?: string | null;
  endTime?: string | null;
  startTimeLocked?: boolean;
  endTimeLocked?: boolean;
};

function TimeFields({ fieldErrors, startTime, endTime, startTimeLocked, endTimeLocked }: TimeFieldsProps) {
  return (
    <div className="grid items-start gap-md md:grid-cols-2">
      <TextField
        size="medium"
        type="time"
        label="시작"
        name="startTime"
        defaultValue={startTime ?? ""}
        disabled={startTimeLocked}
        helper={startTimeLocked ? TIMES_LOCKED_REASON : undefined}
        error={fieldErrors.startTime}
      />
      <TextField
        size="medium"
        type="time"
        label="종료 (선택)"
        name="endTime"
        defaultValue={endTime ?? ""}
        disabled={endTimeLocked}
        error={fieldErrors.endTime}
      />
    </div>
  );
}

function timesOf(values: FormData) {
  return { startTime: textOf(values, "startTime"), endTime: textOf(values, "endTime") || null };
}
