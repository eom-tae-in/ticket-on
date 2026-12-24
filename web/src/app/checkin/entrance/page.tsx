import type { Metadata } from "next";
import { EntranceChoice } from "@/features/checkin/EntranceChoice";

export const metadata: Metadata = { title: "입구 선택" };

export default function CheckinEntrancePage() {
  return <EntranceChoice />;
}
