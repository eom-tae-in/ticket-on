import type { Metadata } from "next";
import { Suspense } from "react";
import { EntryPage } from "@/features/organizer/EntryPage";
import { OrganizerShell } from "@/features/organizer/OrganizerShell";
import { MyProfileScreen } from "@/features/organizer-profile/MyProfileScreen";
import { Loading } from "@/shared/layout/QueryView";
import { singleValue } from "@/shared/navigation/searchParams";

export const metadata: Metadata = { title: "내 프로필" };

/** 주최자를 고른 채 들어오면 그 주최자의 메뉴를 그대로 두고, 아니면 메뉴 없이 보인다 */
export default function MyProfilePage({ searchParams }: PageProps<"/organizer/me">) {
  return (
    <Suspense fallback={<Loading />}>
      {searchParams.then(({ organizer }) => {
        const organizerId = singleValue(organizer);
        return organizerId ? (
          <OrganizerShell organizerId={organizerId}>
            <MyProfileScreen />
          </OrganizerShell>
        ) : (
          <EntryPage>
            <MyProfileScreen />
          </EntryPage>
        );
      })}
    </Suspense>
  );
}
