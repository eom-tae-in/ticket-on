import { Suspense } from "react";
import { EventHomeHeader } from "@/features/event/EventHomeHeader";
import { EventList } from "@/features/event/EventList";
import { eventListFilterOf } from "@/features/event/eventListFilter";
import { Loading } from "@/shared/layout/QueryView";

/** 홈 · 행사 목록 · 검색 */
export default function HomePage({ searchParams }: PageProps<"/">) {
  return (
    <main className="mx-auto min-h-dvh w-full max-w-[1100px] bg-bg-surface pb-3xl">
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
  );
}
