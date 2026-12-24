import type { Metadata } from "next";
import { Suspense } from "react";
import { UnsubscribeMarketing } from "@/features/account/UnsubscribeMarketing";
import { QueryProvider } from "@/shared/api/QueryProvider";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "수신 거부", robots: { index: false } };

export default function UnsubscribePage({ params }: PageProps<"/unsubscribe/[unsubscribeKey]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ unsubscribeKey }) => (
        <QueryProvider>
          <UnsubscribeMarketing unsubscribeKey={unsubscribeKey} />
        </QueryProvider>
      ))}
    </Suspense>
  );
}
