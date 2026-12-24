import type { Metadata } from "next";
import { Suspense } from "react";
import { OwnershipClaimForm } from "@/features/organizer-staff/OwnershipClaimForm";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "소유자 이전 신청" };

export default function OwnershipClaimPage({ params }: PageProps<"/organizer/[organizerId]/staff/ownership-claim">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId }) => (
        <OwnershipClaimForm organizerId={Number(organizerId)} />
      ))}
    </Suspense>
  );
}
