import { addDays, weekdayOf } from "@/shared/lib/koreanTime";

export const WEEKDAYS = ["월", "화", "수", "목", "금", "토", "일"] as const;
/** 한 번에 넣을 수 있는 날의 수. 연도를 잘못 적어 수백 번 보내는 일을 막는다 */
export const MAX_DAYS = 100;

/** 시작일부터 종료일까지 고른 요일의 날짜 — 끝이 비었으면 하루 */
export function daysBetween(firstDate: string, lastDate: string, weekdays: readonly string[]): string[] {
  const days: string[] = [];
  for (let date = firstDate; date && date <= (lastDate || firstDate) && days.length <= MAX_DAYS; date = addDays(date, 1)) {
    if (weekdays.includes(weekdayOf(date))) {
      days.push(date);
    }
  }
  return days;
}
