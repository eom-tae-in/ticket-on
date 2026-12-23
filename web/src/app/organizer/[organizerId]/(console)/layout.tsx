import { Suspense } from "react";
import { OrganizerShell } from "@/features/organizer/OrganizerShell";
import { Loading } from "@/shared/layout/QueryView";

export default function OrganizerConsoleLayout({ params, children }: LayoutProps<"/organizer/[organizerId]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId }) => (
        <OrganizerShell organizerId={organizerId}>{children}</OrganizerShell>
      ))}
    </Suspense>
  );
}
