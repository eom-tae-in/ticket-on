import type { EventPath, EventWizard } from "@/shared/event/organizerEventApi";
import { koreanToday } from "@/shared/lib/koreanTime";
import {
  cancelEventPage,
  cancelSessionPage,
  delayPage,
  interruptionPage,
  performerChangePage,
  postponePage,
  venueChangePage,
} from "@/shared/navigation/organizerPages";
import type { MenuItem } from "@/shared/ui/Menu";
import type { SessionSales } from "./eventConsoleApi";

/** 아직 취소하거나 옮길 것이 남은 상태 */
const CHANGEABLE: readonly EventWizard["status"][] = ["AWAITING_OPEN", "ON_SALE", "SALES_PAUSED", "SALES_CLOSED"];

/** 행사 전체에 하는 일. 취소는 배상이 걸려 소유자만 한다 */
export function eventChangeItems(event: EventPath, status: EventWizard["status"], isOwner: boolean): MenuItem[] {
  if (!CHANGEABLE.includes(status)) {
    return [];
  }
  return [
    { label: "장소 변경 신청", description: "관리자 승인이 필요합니다", href: venueChangePage(event) },
    ...(isOwner ? [{ label: "행사 취소", description: "모두 환불하고 배상합니다", href: cancelEventPage(event) }] : []),
  ];
}

/** 회차 하나에 하는 일. 시작하기 전에는 알리거나 옮기고, 시작한 뒤에는 늦거나 멈춘 것을 처리한다 */
export function sessionChangeItems(event: EventPath, session: SessionSales, isOwner: boolean, now: Date = new Date()): MenuItem[] {
  if (session.state === "CANCELLED") {
    return [];
  }
  const path = { ...event, sessionId: session.sessionId };
  const { before, after } = phasesOf(session, now);
  return [
    ...(before && isOwner ? [{ label: "출연자 변경 알림", href: performerChangePage(path) }] : []),
    ...(before ? [{ label: "연기 신청", href: postponePage(path) }] : []),
    ...(before && isOwner ? [{ label: "회차 취소", href: cancelSessionPage(path) }] : []),
    ...(after && isOwner
      ? [
          { label: "공연 지연 처리", href: delayPage(path) },
          { label: "공연 중단 처리", href: interruptionPage(path) },
        ]
      : []),
  ];
}

/** 종일형은 여는 시각을 모르므로 그날에는 둘 다 보인다. 맞지 않으면 서버가 까닭을 알려 준다 */
function phasesOf({ date, startTime, state }: SessionSales, now: Date): { before: boolean; after: boolean } {
  if (state === "ENDED") {
    return { before: false, after: true };
  }
  if (startTime) {
    const started = now.getTime() >= Date.parse(`${date}T${startTime.slice(0, 5)}:00+09:00`);
    return { before: !started, after: started };
  }
  const today = koreanToday(now);
  return { before: today <= date, after: today >= date };
}
