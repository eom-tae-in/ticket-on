import type { Metadata } from "next";
import { Suspense } from "react";
import { AdminEventPreview } from "@/features/event/AdminEventPreview";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "행사 화면" };

export default function AdminEventPreviewPage({ params }: PageProps<"/admin/event-pages/[publicAddress]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ publicAddress }) => (
        <AdminEventPreview publicAddress={publicAddress} />
      ))}
    </Suspense>
  );
}
