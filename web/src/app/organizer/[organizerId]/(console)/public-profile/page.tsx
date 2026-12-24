import type { Metadata } from "next";
import { Suspense } from "react";
import { PublicProfileScreen } from "@/features/organizer-profile/PublicProfileScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "주최자 공개 정보" };

export default function PublicProfilePage({ params }: PageProps<"/organizer/[organizerId]/public-profile">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId }) => (
        <PublicProfileScreen organizerId={Number(organizerId)} />
      ))}
    </Suspense>
  );
}
