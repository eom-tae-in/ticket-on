import type { Metadata } from "next";
import { AdditionalInfo } from "@/features/account/AdditionalInfo";
import { NarrowPage } from "@/shared/layout/NarrowPage";

export const metadata: Metadata = { title: "추가 정보" };

export default function AdditionalInfoPage() {
  return (
    <NarrowPage title="추가 정보" backHref="/login">
      <AdditionalInfo />
    </NarrowPage>
  );
}
