import type { Metadata } from "next";
import { Suspense } from "react";
import { MyAccountScreen } from "@/features/account/MyAccountScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "계정 정보" };

export default function MyAccountPage({ searchParams }: PageProps<"/my/account">) {
  return (
    <Suspense fallback={<Loading />}>
      {searchParams.then(({ link }) => (
        <MyAccountScreen linkFailed={link === "failed"} />
      ))}
    </Suspense>
  );
}
