import { CalendarX, SearchX } from "lucide-react";
import { call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import { serverApi } from "@/shared/api/serverApi";
import { formatDotPeriod } from "@/shared/lib/koreanTime";
import type { BadgeTone } from "@/shared/ui/Badge";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { EventCard } from "@/shared/ui/EventCard";
import { EventFilterChips } from "./EventFilterChips";
import { EVENT_TYPES, eventListHref, type EventListFilter } from "./eventListFilter";
import { eventPageHref } from "@/shared/event/eventPages";
import { EventSortSheet } from "./EventSortSheet";
import { PageLinks } from "./PageLinks";

type BadgeCode = NonNullable<components["schemas"]["PublicEventCard"]["badge"]>;

const PAGE_SIZE = 20;

const BADGES: Record<BadgeCode, { tone: BadgeTone; label: string }> = {
  ALMOST_SOLD_OUT: { tone: "warning", label: "매진 임박" },
  SOLD_OUT: { tone: "neutral", label: "매진" },
  SALES_PAUSED: { tone: "neutral", label: "판매 일시 중단" },
};

/** 행사 목록 — 거르기, 정렬, 카드, 쪽 넘기기. 서버에서 그린다 */
export async function EventList({ filter }: { filter: EventListFilter }) {
  const { type, category, keyword, sort, page } = filter;
  const api = await serverApi();
  const [list, categories] = await Promise.all([
    call(api.GET("/api/public/events", { params: { query: { type, category, keyword: keyword || undefined, sort, page } } }), {
      loginOptional: true,
    }),
    type && call(api.GET("/api/public/event-categories"), { loginOptional: true }),
  ]);
  const categoryNames = categories && [
    ...(categories.types.find((each) => each.type === type)?.categoryNames ?? []),
    categories.otherCategoryName,
  ];

  return (
    <>
      <EventFilterChips filter={filter} categoryNames={categoryNames} />
      {list.totalCount === 0 ? (
        <NoEvents filter={filter} />
      ) : (
        <>
          <div className="flex items-center justify-between ps-lg pe-2xs">
            <h2 className="text-label-medium text-text-secondary">행사 {list.totalCount.toLocaleString("ko-KR")}</h2>
            <EventSortSheet filter={filter} />
          </div>
          <ul className="grid grid-cols-2 gap-x-sm gap-y-xl px-lg pt-xs md:grid-cols-4 md:gap-x-lg">
            {list.events.map((event) => (
              <li key={event.publicAddress} className="min-w-0">
                <EventCard
                  href={eventPageHref(event.publicAddress)}
                  title={event.title}
                  posterUrl={event.posterUrl}
                  period={formatDotPeriod(event.firstDate, event.lastDate)}
                  venueName={event.venueName}
                  organizerName={event.organizerName}
                  badge={event.badge ? BADGES[event.badge] : undefined}
                />
              </li>
            ))}
          </ul>
          <PageLinks
            page={page}
            lastPage={Math.ceil(list.totalCount / PAGE_SIZE)}
            hrefOf={(target) => eventListHref(filter, { page: target })}
          />
        </>
      )}
    </>
  );
}

function NoEvents({ filter }: { filter: EventListFilter }) {
  const showAll = (
    <ButtonLink href="/" variant="secondary" size="medium">
      전체 행사 보기
    </ButtonLink>
  );
  if (filter.keyword) {
    return (
      <EmptyState
        icon={SearchX}
        title={`'${filter.keyword}' 검색 결과가 없습니다`}
        description="행사 이름이나 주최자 이름으로 다시 찾아 보세요."
        action={showAll}
      />
    );
  }
  return filter.type ? (
    <EmptyState icon={CalendarX} title={`지금 예매할 수 있는 ${filter.category ?? EVENT_TYPES[filter.type]} 행사가 없습니다`} action={showAll} />
  ) : (
    <EmptyState icon={CalendarX} title="지금 예매할 수 있는 행사가 없습니다" />
  );
}
