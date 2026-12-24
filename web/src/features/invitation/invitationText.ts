import { formatMonthDay, formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { formatSession } from "@/shared/lib/sessionTime";
import { ranges } from "@/shared/seatmap/describeSeats";
import type { Delivery, Invitation, InvitationSession, InvitationTicket } from "./invitationApi";

export const KIND_NAMES = { INDIVIDUAL: "개별", GROUP: "단체" } as const;

export const DELIVERY_NAMES: Record<Delivery, string> = { COPY_LINK: "링크 복사", SMS: "문자", EMAIL: "이메일" };

/** 목록 한 칸에 적는 열의 수 */
const SHOWN_ROWS = 2;

/** 회수 · 취소되지 않은 티켓 */
export function liveTickets({ tickets }: Pick<Invitation, "tickets">): InvitationTicket[] {
  return tickets.filter(({ status }) => status !== "CANCELLED");
}

/** 티켓들의 자리를 짧게 — "R석 1열 4–5번, 2열 4–5번". 열이 많으면 "R석 1열 1–4번, 2열 1–4번 외 2석", 좌석이 없으면 "스탠딩A 10장" */
export function describePlaces(labels: readonly string[]): string {
  const rows = new Map<string, { area: string; row: string; numbers: number[] }>();
  const areas = new Map<string, number>();
  for (const label of labels) {
    const seat = /^(.*?)(\d+)열 (\d+)번$/.exec(label);
    if (seat) {
      const [, area, row, number] = seat;
      const found = rows.get(area + row) ?? { area, row, numbers: [] };
      found.numbers.push(Number(number));
      rows.set(area + row, found);
    } else {
      const area = label.split(" · ")[0];
      areas.set(area, (areas.get(area) ?? 0) + 1);
    }
  }
  const all = [...rows.values()];
  const seats = all
    .slice(0, SHOWN_ROWS)
    .map(({ area, row, numbers }, index) => `${index > 0 && all[index - 1].area === area ? "" : area}${row}열 ${ranges(numbers)}번`);
  const hidden = all.slice(SHOWN_ROWS).reduce((count, { numbers }) => count + numbers.length, 0);
  return [seats.join(", ") + (hidden > 0 ? ` 외 ${hidden}석` : ""), ...[...areas].map(([area, count]) => `${area} ${count}장`)]
    .filter(Boolean)
    .join(", ");
}

/** 초대권의 회차 — "3/28 (토) 19:00". 여러 날이면 "5/3 (일) – 5/5 (화) · 3일" */
export function describeSessions(sessions: readonly InvitationSession[]): string {
  const [first, last] = [sessions[0], sessions[sessions.length - 1]];
  if (!first || sessions.length === 1) {
    return first ? formatSession(first) : "";
  }
  return `${formatMonthDayWeekday(first.date)} – ${formatMonthDayWeekday(last.date)} · ${sessions.length}일`;
}

/** 받는 사람 아래 작은 글 */
export function describeInvitation(invitation: Invitation): string {
  const cancelled = invitation.tickets.filter(({ status }) => status === "CANCELLED");
  if (cancelled.length === invitation.tickets.length) {
    const { cancelledAt, statusLabel } = cancelled[cancelled.length - 1];
    return statusLabel === "회수됨" ? `회수 ${cancelledAt ? formatMonthDay(cancelledAt) : ""} · 좌석 잠금 풀림` : statusLabel;
  }
  return [
    invitation.kind === "GROUP" && "담당자 1명에게 링크 1개",
    (invitation.phoneNumber || invitation.email) && (invitation.kind === "GROUP" ? "연락처 있음" : "연락처 있음 · 현장 수동 검색 가능"),
    cancelled.length > 0 && `회수 ${cancelled.length}`,
  ]
    .filter(Boolean)
    .join(" · ");
}

/** 연락처 한 칸에 적은 것 — 전화번호나 이메일 */
export function contactOf(text: string): { email?: string; phoneNumber?: string } {
  const contact = text.trim();
  if (contact === "") {
    return {};
  }
  return contact.includes("@") ? { email: contact } : { phoneNumber: contact };
}
