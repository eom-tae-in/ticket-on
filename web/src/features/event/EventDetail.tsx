import { Building2, Calendar, Clock, Flag, ImageOff, MapPin, MessageCircle, type LucideIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import type { ReactNode } from "react";
import { formatDotDateWeekday } from "@/shared/lib/koreanTime";
import { organizerPageHref } from "@/shared/organizer/publicPages";
import { Badge } from "@/shared/ui/Badge";
import { LinkRow } from "@/shared/ui/LinkRow";
import { CancellationRules } from "./CancellationRules";
import { EventActions } from "./EventActions";
import { EVENT_TYPES } from "./eventListFilter";
import { EventNotice } from "./EventNotice";
import { EventPrices } from "./EventPrices";
import { PageSection } from "@/shared/layout/PageSection";
import { EventSessions } from "./EventSessions";
import { EventTopBar } from "./EventTopBar";
import { eventReportHref } from "@/shared/event/eventPages";
import type { PublicEvent } from "@/shared/event/loadEvent";
import { SellerInformation } from "./SellerInformation";

/** 행사 상세 */
export function EventDetail({ event }: { event: PublicEvent }) {
  const { sessions, defaultOperatingHours: hours } = event;
  return (
    <main className="relative mx-auto w-full max-w-[480px] bg-bg-surface">
      {/* 미리보기 링크는 주최자끼리만 보는 것이라 나누는 버튼을 두지 않는다 */}
      <EventTopBar title={event.title} shareable={!event.preview} />
      <div className="relative flex aspect-[3/4] w-full items-center justify-center overflow-hidden bg-bg-muted">
        {event.posterUrl ? (
          <Image src={event.posterUrl} alt={`${event.title} 포스터`} fill sizes="(min-width: 480px) 480px, 100vw" loading="eager" className="object-cover" />
        ) : (
          <ImageOff aria-hidden className="size-icon-xl text-icon-disabled" />
        )}
      </div>
      <div className="flex flex-col gap-md px-lg py-xl">
        <EventNotice event={event} />
        <div className="flex flex-col gap-xs">
          <div className="flex flex-wrap gap-xs">
            <Badge>
              {EVENT_TYPES[event.type]} · {event.categoryName}
            </Badge>
            {event.minimumAge > 0 && <Badge>{event.minimumAge}세 이상</Badge>}
          </div>
          <h1 className="text-heading-xl text-text-primary">{event.title}</h1>
        </div>
        <ul className="flex flex-col gap-sm text-body-medium text-text-secondary">
          {sessions.length > 0 && (
            <Fact icon={Calendar} name="일정">
              {periodOf(sessions.map((session) => session.date))} ·{" "}
              {event.sessionMode === "ALL_DAY" ? `${sessions.length}일` : `${sessions.length}회차`}
            </Fact>
          )}
          {hours && (
            <Fact icon={Clock} name="운영 시간">
              {hours.openTime} – {hours.closeTime}
              {hours.lastEntryTime && ` · 입장 마감 ${hours.lastEntryTime}`}
            </Fact>
          )}
          <Fact icon={MapPin} name="장소">
            {event.venueName} · {event.venueAddress}
            {event.venueDetails && <span className="block whitespace-pre-line text-text-tertiary">{event.venueDetails}</span>}
            {event.mapLink && (
              <a
                href={event.mapLink}
                target="_blank"
                rel="noopener noreferrer"
                className="-my-xs flex min-h-control-md w-fit items-center text-label-medium text-text-brand"
              >
                지도 보기
              </a>
            )}
          </Fact>
          {event.publicContact && (
            <Fact icon={MessageCircle} name="문의">
              {event.publicContact}
            </Fact>
          )}
        </ul>
        <LinkRow
          href={organizerPageHref(event.organizerId)}
          icon={Building2}
          title={event.organizerName}
          caption={["주최자", event.organizerPastEventCount > 0 && `지난 행사 ${event.organizerPastEventCount}개`]
            .filter(Boolean)
            .join(" · ")}
          badge={event.organizerClosed && <Badge>활동 종료</Badge>}
        />
      </div>
      {sessions.length > 0 && (
        <EventSessions
          sessions={sessions}
          awaitingOpen={event.status === "AWAITING_OPEN"}
          unit={event.zones.some((zone) => zone.kind === "DESIGNATED") ? "석" : "장"}
        />
      )}
      {event.zones.length > 0 && <EventPrices event={event} />}
      <PageSection title="소개">
        <p className="text-body-medium whitespace-pre-line text-text-primary">{event.introduction}</p>
      </PageSection>
      <CancellationRules event={event} />
      <SellerInformation event={event} />
      {!event.preview && (
        <div className="flex justify-center pb-xl">
          <Link
            href={eventReportHref(event.publicAddress)}
            className="inline-flex min-h-control-md items-center gap-2xs text-label-medium text-text-secondary hover:underline"
          >
            <Flag aria-hidden className="size-icon-sm" />이 행사 신고하기
          </Link>
        </div>
      )}
      <EventActions event={event} />
    </main>
  );
}

function Fact({ icon: Icon, name, children }: { icon: LucideIcon; name: string; children: ReactNode }) {
  return (
    <li className="flex items-start gap-xs">
      <Icon aria-hidden className="size-icon-md shrink-0 text-icon-secondary" />
      <div className="min-w-0">
        <span className="sr-only">{name} </span>
        {children}
      </div>
    </li>
  );
}

function periodOf(dates: string[]): string {
  const [first, last] = [dates[0], dates[dates.length - 1]];
  return first === last ? formatDotDateWeekday(first) : `${formatDotDateWeekday(first)} – ${formatDotDateWeekday(last)}`;
}
