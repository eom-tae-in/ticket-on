"use client";

import { useState, type ReactNode } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { textOf } from "@/shared/lib/fieldValues";
import { Chip } from "@/shared/ui/Chip";
import { TextField } from "@/shared/ui/TextField";
import { FormDialog } from "@/shared/ui/FormDialog";
import { daysBetween, MAX_DAYS, WEEKDAYS } from "./scheduleDays";

type ManyDaysDialogProps = {
  title: string;
  /** 무엇이 몇 개 생기는지 — "회차 6개를 추가합니다" */
  summaryOf: (count: number) => string;
  /** 하루를 넣는다 */
  addDay: (date: string, values: FormData) => Promise<unknown>;
  /** 하나라도 넣었으면 부른다 */
  onAdded: () => Promise<unknown>;
  onClose: () => void;
  /** 날짜 말고 함께 적는 칸 */
  children?: (fieldErrors: Readonly<Record<string, string>>) => ReactNode;
};

/** 기간과 요일로 여러 날을 한꺼번에 넣는 창. 중간에 실패하면 거기서 멈추고 몇 개를 넣었는지 알린다 */
export function ManyDaysDialog({ title, summaryOf, addDay, onAdded, onClose, children }: ManyDaysDialogProps) {
  const [weekdays, setWeekdays] = useState<readonly string[]>(WEEKDAYS);
  const [values, setValues] = useState<FormData>();
  const days = values ? daysBetween(textOf(values, "firstDate"), textOf(values, "lastDate"), weekdays) : [];
  const tooMany = days.length > MAX_DAYS;

  async function addAll(submitted: FormData) {
    if (days.length === 0 || tooMany) {
      throw new ApiError(tooMany ? `한 번에 ${MAX_DAYS}일까지 넣을 수 있습니다.` : "넣을 날짜를 골라 주세요.", 0, "", {});
    }
    let added = 0;
    try {
      for (const day of days) {
        await addDay(day, submitted);
        added++;
      }
    } catch (caught) {
      if (added > 0 && caught instanceof ApiError) {
        throw new ApiError(`${added}일을 넣은 뒤 멈췄습니다. ${caught.message}`, caught.status, caught.code, {});
      }
      throw caught;
    } finally {
      if (added > 0) {
        await onAdded();
      }
    }
  }

  return (
    <FormDialog title={title} submitLabel="추가하기" onSubmit={addAll} onClose={onClose} onValuesChange={setValues}>
      {(fieldErrors) => (
        <>
          <div className="grid gap-md md:grid-cols-2">
            <TextField size="medium" type="date" label="시작하는 날" name="firstDate" />
            <TextField size="medium" type="date" label="끝나는 날" name="lastDate" />
          </div>
          <fieldset>
            <legend className="text-label-medium text-text-primary">요일</legend>
            <div className="flex flex-wrap gap-x-2xs">
              {WEEKDAYS.map((weekday) => (
                <Chip
                  key={weekday}
                  selected={weekdays.includes(weekday)}
                  onClick={() =>
                    setWeekdays(weekdays.includes(weekday) ? weekdays.filter((picked) => picked !== weekday) : [...weekdays, weekday])
                  }
                >
                  {weekday}
                </Chip>
              ))}
            </div>
          </fieldset>
          {children?.(fieldErrors)}
          <p role="status" className="text-body-small text-text-secondary">
            {tooMany ? `한 번에 ${MAX_DAYS}일까지 넣을 수 있습니다.` : days.length > 0 && summaryOf(days.length)}
          </p>
        </>
      )}
    </FormDialog>
  );
}
