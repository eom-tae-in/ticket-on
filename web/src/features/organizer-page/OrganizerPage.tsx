import { ExternalLink, ImageOff } from "lucide-react";
import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import { eventPageHref } from "@/shared/event/eventPages";
import { PageSection } from "@/shared/layout/PageSection";
import { PageUnavailable } from "@/shared/layout/PageUnavailable";
import { formatPeriod } from "@/shared/lib/koreanTime";
import { withScheme } from "@/shared/lib/links";
import { staffProfileHref } from "@/shared/organizer/publicPages";
import { STAFF_ROLE_NAMES } from "@/shared/organizer/staffRole";
import { Badge } from "@/shared/ui/Badge";
import { ButtonLink } from "@/shared/ui/Button";
import { InitialAvatar } from "@/shared/ui/InitialAvatar";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { loadOrganizerPage, type OrganizerPageContent } from "./loadPages";
import { PastEvents } from "./PastEvents";
import { snsName } from "./snsName";

const NOT_FOUND = "주최자를 찾을 수 없습니다";

/** 링크 미리보기 — 주최자명과 소개, 로고 */
export async function organizerMetadata(organizerId: string): Promise<Metadata> {
  const organizer = await loadOrganizerPage(organizerId);
  if (!organizer) {
    return { title: NOT_FOUND, robots: { index: false } };
  }
  const description = organizer.introduction?.replace(/\s+/g, " ") ?? `${organizer.name}의 공연과 지난 행사`;
  return {
    title: organizer.name,
    description,
    openGraph: {
      type: "website",
      siteName: "ticket-on",
      title: organizer.name,
      description,
      images: organizer.logoUrl ? [organizer.logoUrl] : [],
    },
  };
}

/** 주최자 페이지 — 누구나 로그인 없이 본다 */
export async function OrganizerPage({ organizerId }: { organizerId: string }) {
  const organizer = await loadOrganizerPage(organizerId);
  return organizer ? <OrganizerPageView organizer={organizer} /> : <PageUnavailable title="주최자" message={NOT_FOUND} />;
}

export function OrganizerPageView({ organizer }: { organizer: OrganizerPageContent }) {
  const { name, introduction, logoUrl, avatar, closed, snsLinks, staff, ongoingEvents, pastEvents } = organizer;
  return (
    <main className="mx-auto min-h-dvh w-full max-w-[480px] bg-bg-surface">
      <TopAppBar title="주최자" titleRepeated backHref="/" />
      <div className="flex flex-col gap-md px-lg py-lg">
        <div className="flex items-center gap-md">
          {logoUrl ? (
            <Image src={logoUrl} alt="" width={64} height={64} unoptimized className="size-5xl shrink-0 rounded-lg object-cover" />
          ) : (
            <InitialAvatar avatar={avatar} shape="organizer" />
          )}
          <div className="flex min-w-0 flex-col items-start gap-2xs">
            <h1 className="max-w-full text-heading-xl break-words text-text-primary">{name}</h1>
            {closed && <Badge>활동 종료</Badge>}
          </div>
        </div>
        {introduction && <p className="text-body-medium break-words whitespace-pre-line text-text-primary">{introduction}</p>}
        {snsLinks.length > 0 && (
          <ul className="-mx-md flex flex-wrap">
            {snsLinks.map((link) => (
              <li key={link}>
                <ButtonLink
                  href={withScheme(link)}
                  target="_blank"
                  rel="noopener noreferrer"
                  variant="tertiary"
                  size="medium"
                  trailingIcon={<ExternalLink aria-hidden className="size-icon-md" />}
                >
                  {snsName(link)}
                </ButtonLink>
              </li>
            ))}
          </ul>
        )}
        {staff.length > 0 && (
          <div>
            <h2 className="text-label-medium text-text-secondary">운영진</h2>
            <ul className="-mx-md flex flex-wrap">
              {staff.map(({ staffAccountId, nickname, role }) => (
                <li key={staffAccountId}>
                  <ButtonLink href={staffProfileHref(staffAccountId)} variant="tertiary" size="medium">
                    {role === "OWNER" ? `${nickname} · ${STAFF_ROLE_NAMES[role]}` : nickname}
                  </ButtonLink>
                </li>
              ))}
            </ul>
          </div>
        )}
      </div>
      {(ongoingEvents.length > 0 || !closed) && (
        <PageSection title="진행 중" caption={ongoingEvents.length > 0 ? String(ongoingEvents.length) : undefined}>
          {ongoingEvents.length > 0 ? (
            <ul className="flex flex-col gap-md">
              {ongoingEvents.map((event) => (
                <li key={event.publicAddress}>
                  <OngoingEvent event={event} />
                </li>
              ))}
            </ul>
          ) : (
            <p className="text-body-medium text-text-secondary">지금 진행 중인 행사가 없습니다.</p>
          )}
        </PageSection>
      )}
      {pastEvents.length > 0 && <PastEvents events={pastEvents} />}
    </main>
  );
}

function OngoingEvent({ event }: { event: OrganizerPageContent["ongoingEvents"][number] }) {
  return (
    <Link href={eventPageHref(event.publicAddress)} className="flex gap-sm rounded-md">
      <span className="relative flex aspect-[3/4] w-[88px] shrink-0 items-center justify-center overflow-hidden rounded-md bg-bg-muted">
        {event.posterUrl ? (
          <Image src={event.posterUrl} alt="" fill unoptimized className="object-cover" />
        ) : (
          <ImageOff aria-hidden className="size-icon-lg text-icon-disabled" />
        )}
      </span>
      <span className="flex min-w-0 flex-col gap-2xs">
        <span className="line-clamp-2 text-heading-small text-text-primary">{event.title}</span>
        <span className="text-body-small text-text-secondary">{formatPeriod(event.firstDate, event.lastDate)}</span>
        <span className="text-body-small text-text-secondary">{event.venueName}</span>
      </span>
    </Link>
  );
}
