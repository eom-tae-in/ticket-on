import { Fragment } from "react";
import { formatLongMonthDay, weekdayOf } from "@/shared/lib/koreanTime";
import { formatSessionTime } from "@/shared/lib/sessionTime";
import { DateChip } from "@/shared/ui/DateChip";
import { SessionOption } from "@/shared/ui/SessionOption";
import { monthOf, sessionStateOf, type Session, type SessionDay } from "./sessionStates";

type SessionDatesProps = { days: SessionDay[]; date: string; onChange: (date: string) => void };

/** 날짜 고르기 — 옆으로 넘기는 한 줄 */
export function SessionDates({ days, date, onChange }: SessionDatesProps) {
  return (
    <section aria-label="날짜" className="flex flex-col gap-sm">
      <h2 className="px-lg text-heading-small text-text-primary">{monthOf(date)}</h2>
      <div className="flex gap-xs overflow-x-auto px-lg py-2xs [scrollbar-width:none]">
        {days.map((day, index) => (
          <Fragment key={day.date}>
            {/* 달이 바뀌는 자리를 알린다 */}
            {index > 0 && monthOf(day.date) !== monthOf(days[index - 1].date) && (
              <span aria-hidden className="flex shrink-0 items-center px-2xs text-label-small text-text-secondary">
                {Number(day.date.slice(5, 7))}월
              </span>
            )}
            <DateChip
              weekday={weekdayOf(day.date)}
              day={Number(day.date.slice(8))}
              label={formatLongMonthDay(day.date)}
              selected={day.date === date}
              unavailable={day.unavailable}
              onClick={() => onChange(day.date)}
            />
          </Fragment>
        ))}
      </div>
    </section>
  );
}

type SessionOptionsProps = {
  /** 행사의 회차. 이 날짜의 것만 보인다 */
  sessions: Session[];
  date: string;
  /** 남은 자리를 세는 말 — 석 · 장 */
  unit: string;
  chosenId?: number;
  onChange: (sessionId: number) => void;
};

/** 그날의 회차 고르기 */
export function SessionOptions({ sessions, date, unit, chosenId, onChange }: SessionOptionsProps) {
  return (
    <fieldset className="flex flex-col gap-xs px-md">
      <legend className="mb-xs px-2xs text-heading-small text-text-primary">{formatLongMonthDay(date)}</legend>
      {sessions
        .filter((session) => session.date === date)
        .map((session) => {
          const state = sessionStateOf(session, unit);
          return (
            <SessionOption
              key={session.sessionId}
              name={`session-${date}`}
              time={formatSessionTime(session)}
              performers={session.performers}
              status={state.label}
              urgent={session.badge === "ALMOST_SOLD_OUT"}
              disabled={!state.selectable}
              checked={chosenId === session.sessionId}
              onChange={() => onChange(session.sessionId)}
            />
          );
        })}
    </fieldset>
  );
}
