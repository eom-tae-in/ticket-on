import type { Metadata } from "next";
import { MarketingScreen } from "@/features/admin-operations/MarketingScreen";

export const metadata: Metadata = { title: "마케팅 발송" };

export default function MarketingScreenPage() {
  return <MarketingScreen />;
}
