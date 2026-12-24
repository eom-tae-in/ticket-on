import { Suspense } from "react";
import { EventHomeHeader } from "@/features/event/EventHomeHeader";
import { EventList } from "@/features/event/EventList";
import { eventListFilterOf } from "@/features/event/eventListFilter";
import { BottomTabs } from "@/shared/layout/BottomTabs";
import { Loading } from "@/shared/layout/QueryView";

/** 홈 · 행사 목록 · 검색 */
export default function HomePage({ searchParams }: PageProps<"/">) {
  return (
    <div className="mx-auto flex min-h-dvh w-full max-w-[1100px] flex-col bg-bg-surface">
      <main className="pb-3xl">
        <Suspense fallback={<Loading />}>
          {searchParams.then((values) => {
            const filter = eventListFilterOf(values);
            return (
              <>
                <EventHomeHeader keyword={filter.keyword} sort={filter.sort} />
                <Suspense fallback={<Loading />}>
                  <EventList filter={filter} />
                </Suspense>
              </>
            );
          })}
        </Suspense>
      </main>
      <div className="contents md:hidden">
        <BottomTabs />
      </div>
    </div>
  );
}
