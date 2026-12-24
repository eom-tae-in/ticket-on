import type { Metadata } from "next";
import { Suspense } from "react";
import { SettlementTab } from "@/features/settlement/SettlementTab";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "정산" };

export default function EventSettlementPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/settlement">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <SettlementTab event={{ organizerId: Number(organizerId), eventId: Number(eventId) }} />
      ))}
    </Suspense>
  );
}
