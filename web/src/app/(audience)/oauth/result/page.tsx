import type { Metadata } from "next";
import { OAuthResult } from "@/features/account/OAuthResult";
import { NarrowPage } from "@/shared/layout/NarrowPage";

export const metadata: Metadata = { title: "로그인" };

export default function OAuthResultPage() {
  return (
    <NarrowPage title="로그인" backHref="/login">
      <OAuthResult />
    </NarrowPage>
  );
}
