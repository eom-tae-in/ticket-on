import type { Metadata } from "next";
import { Suspense } from "react";
import { SettlementReview } from "@/features/admin-operations/SettlementReview";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "정산 완료" };

export default function SettlementReviewPage({ params }: PageProps<"/admin/settlements/[eventId]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ eventId }) => (
        <SettlementReview eventId={Number(eventId)} />
      ))}
    </Suspense>
  );
}
