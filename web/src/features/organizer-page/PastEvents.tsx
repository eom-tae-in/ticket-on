"use client";

import { useState } from "react";
import { eventPageHref } from "@/shared/event/eventPages";
import { PageSection } from "@/shared/layout/PageSection";
import { formatPeriod } from "@/shared/lib/koreanTime";
import { Button } from "@/shared/ui/Button";
import { LinkRow } from "@/shared/ui/LinkRow";
import type { OrganizerPageContent } from "./loadPages";

/** 처음에 보이는 수. 한 줄 더 있을 뿐이면 접지 않는다 */
const COLLAPSED_COUNT = 3;

/** 지난 행사. 처음에는 최근 셋만 보인다 */
export function PastEvents({ events }: { events: OrganizerPageContent["pastEvents"] }) {
  const [expanded, setExpanded] = useState(false);
  const collapsed = !expanded && events.length > COLLAPSED_COUNT + 1;
  return (
    <PageSection title="지난 행사" caption={String(events.length)}>
      <ul>
        {(collapsed ? events.slice(0, COLLAPSED_COUNT) : events).map((event) => (
          <li key={event.publicAddress}>
            <LinkRow
              href={eventPageHref(event.publicAddress)}
              title={event.title}
              caption={`${formatPeriod(event.firstDate, event.lastDate)} · ${event.venueName}`}
            />
          </li>
        ))}
      </ul>
      {collapsed && (
        <Button variant="secondary" size="medium" fullWidth onClick={() => setExpanded(true)}>
          {events.length - COLLAPSED_COUNT}개 더 보기
        </Button>
      )}
    </PageSection>
  );
}
