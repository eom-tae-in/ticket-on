import type { Metadata } from "next";
import { Suspense } from "react";
import { StaffScreen } from "@/features/organizer-staff/StaffScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "운영진" };

export default function StaffPage({ params }: PageProps<"/organizer/[organizerId]/staff">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId }) => (
        <StaffScreen organizerId={Number(organizerId)} />
      ))}
    </Suspense>
  );
}
