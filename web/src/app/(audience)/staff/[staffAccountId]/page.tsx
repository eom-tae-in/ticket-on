import type { Metadata } from "next";
import { Suspense } from "react";
import { StaffProfilePage, staffProfileMetadata } from "@/features/organizer-page/StaffProfilePage";
import { Loading } from "@/shared/layout/QueryView";

type Props = PageProps<"/staff/[staffAccountId]">;

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  return staffProfileMetadata((await params).staffAccountId);
}

/** 운영진 프로필 */
export default function Page({ params }: Props) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ staffAccountId }) => (
        <StaffProfilePage staffAccountId={staffAccountId} />
      ))}
    </Suspense>
  );
}
