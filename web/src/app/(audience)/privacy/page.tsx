import type { Metadata } from "next";
import { PrivacyPolicy } from "@/features/legal/PrivacyPolicy";
import { NarrowPage } from "@/shared/layout/NarrowPage";

export const metadata: Metadata = { title: "개인정보처리방침" };

export default function PrivacyPage() {
  return (
    <NarrowPage title="개인정보처리방침" backHref="/">
      <PrivacyPolicy />
    </NarrowPage>
  );
}
