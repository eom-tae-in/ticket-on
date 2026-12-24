import { formatLead, type BookingForm } from "./bookingForm";

/** 판매 설정에서 고르는 값과 이름 — 행사 만들기와 판매 중 설정이 함께 쓴다 */
export const VISIBILITIES: { value: BookingForm["visibility"]; label: string; description: string }[] = [
  { value: "PUBLIC", label: "공개", description: "목록·검색에 나옵니다" },
  { value: "LINK_ONLY", label: "링크 전용", description: "링크를 아는 사람만 — 목록·검색에 안 나옵니다" },
  { value: "PASSWORD_PROTECTED", label: "암호 보호", description: "링크 + 암호 — 유료 내부 행사용" },
];
export const TICKET_BASES: { value: BookingForm["ticketBasis"]; label: string }[] = [
  { value: "PER_DATE", label: "날짜별" },
  { value: "EVENT_TOTAL", label: "행사 전체" },
  { value: "UNLIMITED", label: "제한 없음" },
];
export const SESSION_CHOICES: { value: BookingForm["sessionChoice"]; label: string }[] = [
  { value: "NONE", label: "제한 없음" },
  { value: "ONE_SESSION_PER_DATE", label: "하루에 한 회차만" },
  { value: "ONE_SESSION_PER_EVENT", label: "행사 전체에서 한 회차만" },
];
const LEAD_MINUTES = [0, 30, 60, 90, 120, 180, 360, 720, 1440];
const AGES = [7, 12, 15, 19];
/** 1인 총 매수를 다시 제한할 때 먼저 채워 두는 수 */
export const DEFAULT_TICKET_LIMIT = "4";

/** 화면에 없는 값으로 저장돼 있어도 그대로 보인다 */
export function withCurrent(options: readonly number[], current: number | null | undefined): number[] {
  return current === null || current === undefined || options.includes(current) ? [...options] : [...options, current];
}

/** 회차 시작 1시간 전 */
export function leadOptions(current: number) {
  return withCurrent(LEAD_MINUTES, current).map((minutes) => ({
    value: String(minutes),
    label: `회차 ${minutes === 0 ? "" : "시작 "}${formatLead(minutes)}`,
  }));
}

/** highest는 고를 수 있는 가장 높은 나이 */
export function ageOptions(current: number | null | undefined, highest = Infinity) {
  const ages = withCurrent(AGES, current).filter((age) => age <= highest);
  return [{ value: "", label: "제한 없음" }, ...ages.map((age) => ({ value: String(age), label: `만 ${age}세 이상` }))];
}
