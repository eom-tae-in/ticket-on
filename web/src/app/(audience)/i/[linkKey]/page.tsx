import type { Metadata } from "next";
import { Suspense } from "react";
import { InvitationPage } from "@/features/ticket/InvitationPage";
import { Loading } from "@/shared/layout/QueryView";

/** 주소가 곧 초대권을 여는 열쇠다. 검색에 걸리거나 다른 사이트로 주소가 넘어가지 않게 한다 */
export const metadata: Metadata = { title: "초대권", robots: { index: false, follow: false }, referrer: "no-referrer" };

/** 초대권 링크. 로그인하지 않아도 열린다 */
export default function Page({ params }: PageProps<"/i/[linkKey]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ linkKey }) => (
        <InvitationPage linkKey={linkKey} />
      ))}
    </Suspense>
  );
}
