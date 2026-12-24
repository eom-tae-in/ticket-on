import { Suspense } from "react";
import { MyTicketsScreen } from "@/features/ticket/MyTicketsScreen";
import { Loading } from "@/shared/layout/QueryView";
import { singleValue } from "@/shared/navigation/searchParams";

/** 내 티켓 · 예매 내역 */
export default function MyTicketsPage({ searchParams }: PageProps<"/tickets">) {
  return (
    <Suspense fallback={<Loading />}>
      {searchParams.then(({ tab }) => (
        <MyTicketsScreen tab={singleValue(tab) === "past" ? "past" : "upcoming"} />
      ))}
    </Suspense>
  );
}
