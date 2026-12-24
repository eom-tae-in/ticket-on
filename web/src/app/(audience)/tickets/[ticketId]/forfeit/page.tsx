import { Suspense } from "react";
import { DayForfeitScreen } from "@/features/ticket/DayForfeitScreen";
import { Loading } from "@/shared/layout/QueryView";

/** 묶음권 · 그날 포기 */
export default function DayForfeitPage({ params }: PageProps<"/tickets/[ticketId]/forfeit">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ ticketId }) => (
        <DayForfeitScreen ticketId={Number(ticketId)} />
      ))}
    </Suspense>
  );
}
