import type { Metadata } from "next";
import { Suspense } from "react";
import { SharedTicketPage } from "@/features/ticket/SharedTicketPage";
import { Loading } from "@/shared/layout/QueryView";

/** 주소가 곧 입장 열쇠다. 검색에 걸리거나 다른 사이트로 주소가 넘어가지 않게 한다 */
export const metadata: Metadata = { title: "공유받은 티켓", robots: { index: false, follow: false }, referrer: "no-referrer" };

/** 공유받은 티켓. 로그인하지 않아도 열린다 */
export default function Page({ params }: PageProps<"/t/[qrKey]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ qrKey }) => (
        <SharedTicketPage qrKey={qrKey} />
      ))}
    </Suspense>
  );
}
