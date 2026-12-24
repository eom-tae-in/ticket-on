import type { Metadata } from "next";
import { OpenAlertsScreen } from "@/features/notification/OpenAlertsScreen";

export const metadata: Metadata = { title: "오픈 알림" };

export default function OpenAlertsPage() {
  return <OpenAlertsScreen />;
}
