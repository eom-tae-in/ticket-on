"use client";

import { useQuery } from "@tanstack/react-query";
import type { ReactNode } from "react";
import { eventPartKey, getEventWizard, type EventPath } from "@/shared/event/organizerEventApi";
import { EventBreadcrumb } from "@/shared/layout/EventConsoleHeader";
import { bookingStatusPage } from "@/shared/navigation/organizerPages";
import { PageHeader } from "@/shared/ui/PageHeader";

type EventChangePageProps = {
  path: EventPath;
  title: string;
  description?: ReactNode;
  /** 자리 표시에 덧붙일 회차 */
  session?: string;
  children: ReactNode;
};

/** 행사를 취소하거나 옮기는 화면의 틀 — 내 행사 / 행사 / 회차 */
export function EventChangePage({ path, title, description, session, children }: EventChangePageProps) {
  const event = useQuery({ queryKey: eventPartKey(path, "wizard"), queryFn: () => getEventWizard(path) });
  const eventTitle = event.data?.basicInformation.title;

  return (
    <>
      <PageHeader
        breadcrumb={
          <EventBreadcrumb
            organizerId={path.organizerId}
            trail={[
              ...(eventTitle ? [{ label: eventTitle, href: bookingStatusPage(path.organizerId, path.eventId) }] : []),
              { label: session ?? title },
            ]}
          />
        }
        title={title}
        description={description}
      />
      <div className="max-w-[640px]">{children}</div>
    </>
  );
}
