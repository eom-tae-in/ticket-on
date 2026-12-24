import { Suspense } from "react";
import { TicketScreen } from "@/features/ticket/TicketScreen";
import { Loading } from "@/shared/layout/QueryView";

/** 티켓(QR) */
export default function TicketPage({ params }: PageProps<"/tickets/[ticketId]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ ticketId }) => (
        <TicketScreen ticketId={Number(ticketId)} />
      ))}
    </Suspense>
  );
}
