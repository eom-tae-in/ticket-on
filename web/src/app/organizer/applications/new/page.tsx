import type { Metadata } from "next";
import { Suspense } from "react";
import { ApplicationForm, ReopeningForm } from "@/features/organizer/ApplicationForm";
import { Loading } from "@/shared/layout/QueryView";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "주최자 신청" };

export default function NewApplicationPage({ searchParams }: PageProps<"/organizer/applications/new">) {
  return (
    <Suspense fallback={<Loading />}>
      {searchParams.then(({ reopen }) => {
        const closedOrganizerId = singleValue(reopen);
        return closedOrganizerId ? <ReopeningForm organizerId={closedOrganizerId} /> : <ApplicationForm />;
      })}
    </Suspense>
  );
}
