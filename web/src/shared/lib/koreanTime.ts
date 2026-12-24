/**
 * 서버가 준 날짜(2026-03-10)와 일시(2026-03-10T14:02:00+09:00)를 화면 글자로 바꾼다.
 *
 * 서버는 늘 한국 시각으로 준다. 보는 사람의 휴대폰이 다른 시간대여도 공연 시각이 바뀌지 않게, 적힌 숫자를 그대로 읽는다.
 */
const WEEKDAYS = ["일", "월", "화", "수", "목", "금", "토"];

function partsOf(text: string) {
  const [year, month, day] = text.slice(0, 10).split("-").map(Number);
  return { year, month, day };
}

/** 화 */
export function weekdayOf(text: string): string {
  const { year, month, day } = partsOf(text);
  return WEEKDAYS[new Date(Date.UTC(year, month - 1, day)).getUTCDay()];
}

/** 3/10 */
export function formatMonthDay(text: string): string {
  const { month, day } = partsOf(text);
  return `${month}/${day}`;
}

/** 3/10 (화) */
export function formatMonthDayWeekday(text: string): string {
  return `${formatMonthDay(text)} (${weekdayOf(text)})`;
}

/** 14:02 */
export function formatTime(text: string): string {
  return text.slice(11, 16);
}

/** 2026.3.10 */
export function formatFullDate(text: string): string {
  const { year, month, day } = partsOf(text);
  return `${year}.${month}.${day}`;
}

/** 3월 10일 (화) */
export function formatLongMonthDay(text: string): string {
  const { month, day } = partsOf(text);
  return `${month}월 ${day}일 (${weekdayOf(text)})`;
}

/** 한국 날짜로 오늘 — 2026-03-10 */
export function koreanToday(now: Date = new Date()): string {
  return new Intl.DateTimeFormat("sv-SE", { timeZone: "Asia/Seoul" }).format(now);
}

/** 날짜에 며칠을 더한다. 2026-02-28 + 1 = 2026-03-01 */
export function addDays(date: string, days: number): string {
  const { year, month, day } = partsOf(date);
  return new Date(Date.UTC(year, month - 1, day + days)).toISOString().slice(0, 10);
}

/** 3.10 */
export function formatDotDate(text: string): string {
  const { month, day } = partsOf(text);
  return `${month}.${day}`;
}

/** 3.10, 올해가 아니면 2025.3.10 */
export function formatPastDate(text: string, today: string = koreanToday()): string {
  return partsOf(text).year === partsOf(today).year ? formatDotDate(text) : formatFullDate(text);
}

/** 3.10 – 3.22. 하루면 3.28 */
export function formatDotPeriod(firstDate: string, lastDate: string): string {
  return firstDate === lastDate ? formatDotDate(firstDate) : `${formatDotDate(firstDate)} – ${formatDotDate(lastDate)}`;
}

/** 3.10 – 3.22. 하루면 3.10, 올해가 아니면 2025.12.5 – 12.14 */
export function formatPeriod(firstDate: string, lastDate: string, today: string = koreanToday()): string {
  const [first, last, current] = [partsOf(firstDate), partsOf(lastDate), partsOf(today)];
  const start = `${first.year === current.year ? "" : `${first.year}.`}${first.month}.${first.day}`;
  if (firstDate === lastDate) {
    return start;
  }
  return `${start} – ${last.year === first.year ? "" : `${last.year}.`}${last.month}.${last.day}`;
}

/** 오늘이면 23:14, 아니면 3/9 23:14 */
export function formatRecentTime(text: string, today: string = koreanToday()): string {
  return text.startsWith(today) ? formatTime(text) : `${formatMonthDay(text)} ${formatTime(text)}`;
}

/** 3.10 (화) */
export function formatDotDateWeekday(text: string): string {
  return `${formatDotDate(text)} (${weekdayOf(text)})`;
}

/** 3월 22일 */
export function formatLongDate(text: string): string {
  const { month, day } = partsOf(text);
  return `${month}월 ${day}일`;
}
