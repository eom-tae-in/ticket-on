import type { components } from "@/shared/api/schema";

/** 운영진이 참여했거나 참여하는 주최자 */
export type Participation = components["schemas"]["ParticipatedOrganizer"];

/** 지금 참여하는 곳이 먼저, 그 안에서는 나중에 시작한 곳이 먼저 */
export function recentFirst(one: Participation, other: Participation): number {
  return Number(Boolean(one.endedAt)) - Number(Boolean(other.endedAt)) || other.startedAt.localeCompare(one.startedAt);
}

/** 2019~, 2023~2024, 한 해 안이면 2023 */
export function yearsOf({ startedAt, endedAt }: Pick<Participation, "startedAt" | "endedAt">): string {
  const [start, end] = [startedAt.slice(0, 4), endedAt?.slice(0, 4)];
  if (!end) {
    return `${start}~`;
  }
  return start === end ? start : `${start}~${end}`;
}
