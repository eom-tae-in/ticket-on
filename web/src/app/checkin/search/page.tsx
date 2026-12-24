import type { Metadata } from "next";
import { ManualSearch } from "@/features/checkin/ManualSearch";

export const metadata: Metadata = { title: "수동 검색" };

export default function CheckinSearchPage() {
  return <ManualSearch />;
}
