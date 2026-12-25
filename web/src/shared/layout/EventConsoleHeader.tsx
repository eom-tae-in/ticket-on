import Link from "next/link";
import type { ReactNode } from "react";
import { EVENT_STATUSES } from "@/shared/event/eventStatuses";
import type { EventSchedule, EventWizard } from "@/shared/event/organizerEventApi";
import { formatMonthDay, formatPeriod, formatTime } from "@/shared/lib/koreanTime";
import { formatSession } from "@/shared/lib/sessionTime";
import { bookingStatusPage, checkinSetupPage, entryStatusPage, eventSettingsPage, eventsPage, invitationsPage, settlementPage } from "@/shared/navigation/organizerPages";
import { ButtonLink } from "@/shared/ui/Button";
import { PageHeader } from "@/shared/ui/PageHeader";
import { Tabs } from "@/shared/ui/Tabs";

/** 행사 운영 화면의 탭 */
const TABS = [
  { key: "bookings", label: "예매 현황", page: bookingStatusPage },
  { key: "entries", label: "입장 현황", page: entryStatusPage },
  { key: "invitations", label: "관계자석 · 초대권", page: invitationsPage },
  { key: "checkin", label: "검표", page: checkinSetupPage },
  { key: "settlement", label: "정산", page: settlementPage },
  { key: "settings", label: "설정", page: eventSettingsPage },
] as const;

type EventConsoleHeaderProps = {
  organizerId: number;
  event: EventWizard;
  schedule: EventSchedule;
  tab: (typeof TABS)[number]["key"];
  /** 상태 옆에 적을 글. 없으면 일정과 장소 */
  note?: string;
  /** [관객 화면 보기] 오른쪽의 주요 행동 */
  action?: ReactNode;
};

/** 판매를 시작한 행사를 운영하는 화면의 머리 — 행사 이름과 상태, 탭 */
export function EventConsoleHeader({ organizerId, event, schedule, tab, note, action }: EventConsoleHeaderProps) {
  const { title, venueName } = event.basicInformation;
  const { bookingOpensAt } = event.bookingSettings;
  const description = [
    EVENT_STATUSES[event.status].name,
    ...(note
      ? [note]
      : [
          describeDates(schedule),
          event.status === "AWAITING_OPEN" && bookingOpensAt && `오픈 ${formatMonthDay(bookingOpensAt)} ${formatTime(bookingOpensAt)}`,
          venueName,
        ]),
  ];

  return (
    <div className="pb-xl">
      <PageHeader
        breadcrumb={<EventBreadcrumb organizerId={organizerId} trail={[{ label: title }]} />}
        title={title}
        description={description.filter(Boolean).join(" · ")}
        actions={
          <>
            <ButtonLink href={`/events/${event.publicAddress}`} target="_blank" variant="secondary" size="medium">
              관객 화면 보기
            </ButtonLink>
            {action}
          </>
        }
      />
      <Tabs
        label="행사 메뉴"
        tabs={TABS.map(({ key, label, page }) => ({ label, href: page(organizerId, event.eventId), selected: key === tab }))}
      />
    </div>
  );
}

/** 내 행사 / 행사 이름 / … — 마지막은 지금 화면이라 누르지 않는다 */
export function EventBreadcrumb({ organizerId, trail }: { organizerId: number; trail: readonly { label: string; href?: string }[] }) {
  return (
    <nav aria-label="지금 위치" className="flex flex-wrap gap-xs">
      {[{ label: "내 행사", href: eventsPage(organizerId) }, ...trail].map(({ label, href }, index) => (
        <span key={label} className="flex items-center gap-xs">
          {index > 0 && <span aria-hidden>/</span>}
          {href ? (
            <Link href={href} className="flex min-h-control-md items-center hover:text-text-primary md:min-h-0">
              {label}
            </Link>
          ) : (
            label
          )}
        </span>
      ))}
    </nav>
  );
}

/** 회차가 하나면 "3/28 (토) 19:00", 여럿이면 "3.10 – 3.22 · 8회차" */
function describeDates({ dates }: EventSchedule): string | undefined {
  const sessions = dates.flatMap(({ date, sessions: ofDate }) => ofDate.map(({ startTime }) => ({ date, startTime })));
  const [first, last] = [sessions[0], sessions[sessions.length - 1]];
  if (!first || sessions.length === 1) {
    return first && formatSession(first);
  }
  return `${formatPeriod(first.date, last.date)} · ${sessions.length}회차`;
}
