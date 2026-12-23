import type { Metadata } from "next";
import { TermsOfService } from "@/features/legal/TermsOfService";
import { NarrowPage } from "@/shared/layout/NarrowPage";

export const metadata: Metadata = { title: "이용약관" };

export default function TermsPage() {
  return (
    <NarrowPage title="이용약관" backHref="/">
      <TermsOfService />
    </NarrowPage>
  );
}
